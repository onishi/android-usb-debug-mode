package com.onishi.androidusbdebugmode

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat

/** 切替直後の表示を保持する状態。アプリ画面とタイルで共有する。 */
object PendingToggles {
    val usb = PendingToggleState()
    val wifi = PendingToggleState()
}

/**
 * USB デバッグ／ワイヤレスデバッグの状態変化を監視する。
 * USB デバッグの ON/OFF は USB 構成の切替を伴うため USB_STATE も監視する。
 */
class DebugStateWatcher(
    private val context: Context,
    private val onChange: () -> Unit,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val delayedChange = Runnable { onChange() }
    private var watching = false

    private val usbStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            onChange()
        }
    }

    private val settingsObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            this@DebugStateWatcher.onChange()
        }
    }

    fun start() {
        if (watching) return
        watching = true
        ContextCompat.registerReceiver(
            context,
            usbStateReceiver,
            IntentFilter(ACTION_USB_STATE),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        listOf(Settings.Global.ADB_ENABLED, ADB_WIFI_ENABLED).forEach { key ->
            context.contentResolver.registerContentObserver(Settings.Global.getUriFor(key), false, settingsObserver)
        }
    }

    fun stop() {
        if (!watching) return
        watching = false
        context.unregisterReceiver(usbStateReceiver)
        context.contentResolver.unregisterContentObserver(settingsObserver)
        handler.removeCallbacks(delayedChange)
    }

    /** 切替後、OS 側の反映が遅れたままでも保留表示のタイムアウト後に実際の状態へ戻す。 */
    fun scheduleRecheck() {
        handler.removeCallbacks(delayedChange)
        handler.postDelayed(delayedChange, PendingToggleState.DEFAULT_TIMEOUT_MILLIS + 100L)
    }

    private companion object {
        const val ACTION_USB_STATE = "android.hardware.usb.action.USB_STATE"
        const val ADB_WIFI_ENABLED = "adb_wifi_enabled"
    }
}
