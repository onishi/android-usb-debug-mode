package com.onishi.androidusbdebugmode

import android.Manifest
import android.content.Context
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.provider.Settings

class UsbDebugController(
    private val settingsAccess: UsbDebugSettingsAccess,
) {
    fun loadStatus(): UsbDebugStatus {
        val hasPermission = settingsAccess.hasWriteSecureSettingsPermission()
        val adbReadback = if (hasPermission) {
            resolveAdbEnabled(
                settingsValue = settingsAccess.readAdbEnabledOrNull(),
                usbAdbFunctionActive = settingsAccess.readUsbAdbFunctionActiveOrNull(),
            )
        } else {
            null
        }
        val adbWifiReadback = if (hasPermission) settingsAccess.readAdbWifiEnabledOrNull() else null

        return UsbDebugStatus(
            hasWriteSecureSettingsPermission = hasPermission,
            adbEnabledReadback = adbReadback,
            adbWifiEnabledReadback = adbWifiReadback,
            note = buildStatusNote(hasPermission, adbReadback, adbWifiReadback),
        )
    }

    fun setUsbDebugging(enabled: Boolean): ToggleResult {
        if (!hasWriteSecureSettingsPermission()) {
            return ToggleResult.Failure(
                message = "WRITE_SECURE_SETTINGS がありません。USB 接続中に adb で権限付与してください。",
            )
        }

        return runCatching {
            val targetValue = adbEnabledValue(enabled)
            val success = settingsAccess.writeAdbEnabled(targetValue)

            if (success) {
                ToggleResult.Success(
                    message = if (enabled) {
                        "USB デバッグを ON に切り替えました。"
                    } else {
                        "USB デバッグを OFF に切り替えました。現在の adb 接続は切断される可能性があります。"
                    },
                )
            } else {
                ToggleResult.Failure(
                    message = "Settings.Global.ADB_ENABLED の更新に失敗しました。",
                )
            }
        }.getOrElse { error ->
            ToggleResult.Failure(
                message = "USB デバッグ切替に失敗しました: ${error.message ?: error::class.java.simpleName}",
                cause = error,
            )
        }
    }

    fun setWifiDebugging(enabled: Boolean): ToggleResult {
        if (!hasWriteSecureSettingsPermission()) {
            return ToggleResult.Failure(
                message = "WRITE_SECURE_SETTINGS がありません。USB 接続中に adb で権限付与してください。",
            )
        }

        return runCatching {
            val targetValue = adbEnabledValue(enabled)
            val success = settingsAccess.writeAdbWifiEnabled(targetValue)

            if (success) {
                ToggleResult.Success(
                    message = if (enabled) {
                        "ワイヤレスデバッグを ON に切り替えました。"
                    } else {
                        "ワイヤレスデバッグを OFF に切り替えました。現在の接続は切断される可能性があります。"
                    },
                )
            } else {
                ToggleResult.Failure(
                    message = "adb_wifi_enabled の更新に失敗しました。",
                )
            }
        }.getOrElse { error ->
            ToggleResult.Failure(
                message = "ワイヤレスデバッグ切替に失敗しました: ${error.message ?: error::class.java.simpleName}",
                cause = error,
            )
        }
    }

    /**
     * 一部の端末（Android 17 の Pixel など）では、アプリから読んだ ADB_ENABLED が実際の値に関係なく 0 になる。
     * USB_STATE ブロードキャストの adb フラグが true なら、USB デバッグは有効とみなす。
     */
    fun resolveAdbEnabled(settingsValue: Int?, usbAdbFunctionActive: Boolean?): Int? {
        if (settingsValue == 1 || usbAdbFunctionActive == true) {
            return 1
        }
        return settingsValue
    }

    fun adbEnabledValue(enabled: Boolean): Int = if (enabled) 1 else 0

    fun nextEnabledState(currentValue: Int?): Boolean = currentValue != 1

    fun hasWriteSecureSettingsPermission(): Boolean {
        return settingsAccess.hasWriteSecureSettingsPermission()
    }

    private fun buildStatusNote(hasPermission: Boolean, adbReadback: Int?, adbWifiReadback: Int?): String {
        if (!hasPermission) {
            return "権限未付与です。adb で WRITE_SECURE_SETTINGS を付与してください。"
        }

        val adbNote = when (adbReadback) {
            1 -> "ADB_ENABLED の読み取り値は 1 です。"
            0 -> "ADB_ENABLED の読み取り値は 0 です。端末によっては常に 0 を返します。"
            else -> "ADB_ENABLED の読み取りに失敗しました。端末実装により取得できない場合があります。"
        }
        val wifiNote = when (adbWifiReadback) {
            1 -> "adb_wifi_enabled の読み取り値は 1 です。"
            0 -> "adb_wifi_enabled の読み取り値は 0 です。"
            else -> "adb_wifi_enabled の読み取りに失敗しました。端末により非対応の可能性があります。"
        }

        return "$adbNote\n$wifiNote"
    }
}

interface UsbDebugSettingsAccess {
    fun hasWriteSecureSettingsPermission(): Boolean

    fun readAdbEnabledOrNull(): Int?
    fun readUsbAdbFunctionActiveOrNull(): Boolean?
    fun readAdbWifiEnabledOrNull(): Int?

    fun writeAdbEnabled(value: Int): Boolean
    fun writeAdbWifiEnabled(value: Int): Boolean
}

class AndroidUsbDebugSettingsAccess(
    private val context: Context,
) : UsbDebugSettingsAccess {
    override fun hasWriteSecureSettingsPermission(): Boolean {
        return context.checkCallingOrSelfPermission(
            Manifest.permission.WRITE_SECURE_SETTINGS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun readAdbEnabledOrNull(): Int? {
        return runCatching {
            Settings.Global.getInt(
                context.contentResolver,
                Settings.Global.ADB_ENABLED,
            )
        }.getOrNull()
    }

    override fun readUsbAdbFunctionActiveOrNull(): Boolean? {
        return runCatching {
            val intent = context.registerReceiver(null, IntentFilter(ACTION_USB_STATE))
            if (intent?.hasExtra(USB_FUNCTION_ADB) == true) {
                intent.getBooleanExtra(USB_FUNCTION_ADB, false)
            } else {
                null
            }
        }.getOrNull()
    }

    override fun writeAdbEnabled(value: Int): Boolean {
        return Settings.Global.putInt(
            context.contentResolver,
            Settings.Global.ADB_ENABLED,
            value,
        )
    }

    override fun readAdbWifiEnabledOrNull(): Int? {
        return runCatching {
            Settings.Global.getInt(
                context.contentResolver,
                "adb_wifi_enabled",
            )
        }.getOrNull()
    }

    override fun writeAdbWifiEnabled(value: Int): Boolean {
        return Settings.Global.putInt(
            context.contentResolver,
            "adb_wifi_enabled",
            value,
        )
    }

    private companion object {
        // UsbManager.ACTION_USB_STATE / USB_FUNCTION_ADB は @hide のため文字列で参照する
        const val ACTION_USB_STATE = "android.hardware.usb.action.USB_STATE"
        const val USB_FUNCTION_ADB = "adb"
    }
}
