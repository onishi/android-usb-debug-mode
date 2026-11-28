package com.onishi.androidusbdebugmode

import android.content.Intent
import android.os.Bundle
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
        renderStatus()
    }

    private fun renderStatus() {
        val status = controller.loadStatus()
        val hasPermission = status.hasWriteSecureSettingsPermission

        permissionValueView.text = if (hasPermission) {
            getString(R.string.permission_granted)
        } else {
            getString(R.string.permission_missing)
        }
        readbackValueView.text = status.adbEnabledReadback?.toString() ?: getString(R.string.readback_unknown)
        wifiReadbackValueView.text = status.adbWifiEnabledReadback?.toString() ?: getString(R.string.readback_unknown)
        debugToggle.isEnabled = hasPermission
        debugToggle.isChecked = status.adbEnabledReadback == 1
        wifiDebugToggle.isEnabled = hasPermission
        wifiDebugToggle.isChecked = status.adbWifiEnabledReadback == 1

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

    private fun applyToggle(enabled: Boolean, isWifi: Boolean) {
        val result = if (isWifi) {
            controller.setWifiDebugging(enabled)
        } else {
            controller.setUsbDebugging(enabled)
        }
        when (result) {
            is ToggleResult.Success -> showMessage(result.message)
            is ToggleResult.Failure -> {
                if (isWifi) {
                    wifiDebugToggle.isChecked = !enabled
                } else {
                    debugToggle.isChecked = !enabled
                }
                showMessage(result.message)
            }
        }
        renderStatus()
    }

    private fun showMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
