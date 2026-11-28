package com.onishi.androidusbdebugmode

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.materialswitch.MaterialSwitch

class MainActivity : AppCompatActivity() {
    private lateinit var controller: UsbDebugController

    private lateinit var overallStatusValueView: TextView
    private lateinit var permissionValueView: TextView
    private lateinit var readbackValueView: TextView
    private lateinit var wifiReadbackValueView: TextView
    private lateinit var debugToggle: MaterialSwitch
    private lateinit var wifiDebugToggle: MaterialSwitch

    private val mainHandler = Handler(Looper.getMainLooper())
    private val usbPending = PendingToggleState()
    private val wifiPending = PendingToggleState()
    private val renderRunnable = Runnable { renderStatus() }

    // USB デバッグの ON/OFF は USB 構成の切替を伴うため、USB_STATE の更新で再描画する
    private val usbStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            renderStatus()
        }
    }

    // 開発者向けオプションやタイルなど、アプリ外での変更を反映する
    private val settingsObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            renderStatus()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        controller = UsbDebugController(AndroidUsbDebugSettingsAccess(applicationContext))

        overallStatusValueView = findViewById(R.id.overallStatusValue)
        permissionValueView = findViewById(R.id.permissionValue)
        readbackValueView = findViewById(R.id.readbackValue)
        wifiReadbackValueView = findViewById(R.id.wifiReadbackValue)
        debugToggle = findViewById(R.id.debugToggle)
        wifiDebugToggle = findViewById(R.id.wifiDebugToggle)

        findViewById<Button>(R.id.refreshButton).setOnClickListener {
            renderStatus()
        }
        debugToggle.setOnCheckedChangeListener { _, isChecked ->
            if (!debugToggle.isPressed) {
                return@setOnCheckedChangeListener
            }
            applyToggle(enabled = isChecked, isWifi = false)
        }
        wifiDebugToggle.setOnCheckedChangeListener { _, isChecked ->
            if (!wifiDebugToggle.isPressed) {
                return@setOnCheckedChangeListener
            }
            applyToggle(enabled = isChecked, isWifi = true)
        }
        val openDeveloperOptions = {
            runCatching {
                startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
            }.onFailure {
                showMessage("開発者向けオプションを開けませんでした。")
            }
        }
        findViewById<Button>(R.id.openDeveloperOptionsButton).setOnClickListener { openDeveloperOptions() }
        findViewById<Button>(R.id.openDeveloperOptionsButtonSecondary).setOnClickListener { openDeveloperOptions() }

        renderStatus()
    }

    override fun onResume() {
        super.onResume()
        ContextCompat.registerReceiver(
            this,
            usbStateReceiver,
            IntentFilter(ACTION_USB_STATE),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        listOf(Settings.Global.ADB_ENABLED, ADB_WIFI_ENABLED).forEach { key ->
            contentResolver.registerContentObserver(Settings.Global.getUriFor(key), false, settingsObserver)
        }
        renderStatus()
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(usbStateReceiver)
        contentResolver.unregisterContentObserver(settingsObserver)
        mainHandler.removeCallbacks(renderRunnable)
    }

    private fun renderStatus() {
        val status = controller.loadStatus()
        val hasPermission = status.hasWriteSecureSettingsPermission

        permissionValueView.text = if (hasPermission) {
            getString(R.string.permission_granted)
        } else {
            getString(R.string.permission_missing)
        }
        val usbEnabled = usbPending.resolve(observed = status.adbEnabledReadback == 1)
        val wifiEnabled = wifiPending.resolve(observed = status.adbWifiEnabledReadback == 1)
        readbackValueView.text = displayReadback(status.adbEnabledReadback, usbEnabled)
        wifiReadbackValueView.text = displayReadback(status.adbWifiEnabledReadback, wifiEnabled)
        debugToggle.isEnabled = hasPermission
        debugToggle.isChecked = usbEnabled
        wifiDebugToggle.isEnabled = hasPermission
        wifiDebugToggle.isChecked = wifiEnabled

        if (hasPermission) {
            overallStatusValueView.text = getString(R.string.status_ready)
            overallStatusValueView.setBackgroundResource(R.drawable.pill_status_neutral)
            overallStatusValueView.setTextColor(ContextCompat.getColor(this, R.color.ink_900))
        } else {
            overallStatusValueView.text = getString(R.string.status_permission_missing)
            overallStatusValueView.setBackgroundResource(R.drawable.pill_status_neutral)
            overallStatusValueView.setTextColor(ContextCompat.getColor(this, R.color.ink_900))
        }
    }

    private fun displayReadback(readback: Int?, shownEnabled: Boolean): String {
        if (readback == null && !shownEnabled) {
            return getString(R.string.readback_unknown)
        }
        return controller.adbEnabledValue(shownEnabled).toString()
    }

    private fun applyToggle(enabled: Boolean, isWifi: Boolean) {
        val result = if (isWifi) {
            controller.setWifiDebugging(enabled)
        } else {
            controller.setUsbDebugging(enabled)
        }
        val pending = if (isWifi) wifiPending else usbPending
        when (result) {
            is ToggleResult.Success -> {
                pending.start(target = enabled)
                showMessage(result.message)
            }
            is ToggleResult.Failure -> {
                pending.clear()
                showMessage(result.message)
            }
        }
        renderStatus()
        // OS 側の反映が遅れたままでも、タイムアウト後に実際の状態へ戻す
        mainHandler.removeCallbacks(renderRunnable)
        mainHandler.postDelayed(renderRunnable, PendingToggleState.DEFAULT_TIMEOUT_MILLIS + 100L)
    }

    private fun showMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private companion object {
        const val ACTION_USB_STATE = "android.hardware.usb.action.USB_STATE"
        const val ADB_WIFI_ENABLED = "adb_wifi_enabled"
    }
}
