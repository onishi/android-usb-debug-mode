package com.onishi.androidusbdebugmode

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsbDebugControllerTest {
    @Test
    fun `adbEnabledValue returns 1 when enabled is true`() {
        val controller = UsbDebugController(FakeSettingsAccess(permissionGranted = true))

        assertEquals(1, controller.adbEnabledValue(enabled = true))
    }

    @Test
    fun `adbEnabledValue returns 0 when enabled is false`() {
        val controller = UsbDebugController(FakeSettingsAccess(permissionGranted = true))

        assertEquals(0, controller.adbEnabledValue(enabled = false))
    }

    @Test
    fun `nextEnabledState returns false when current value is 1`() {
        val controller = UsbDebugController(FakeSettingsAccess(permissionGranted = true))

        assertEquals(false, controller.nextEnabledState(currentValue = 1))
    }

    @Test
    fun `nextEnabledState returns true when current value is 0`() {
        val controller = UsbDebugController(FakeSettingsAccess(permissionGranted = true))

        assertEquals(true, controller.nextEnabledState(currentValue = 0))
    }

    @Test
    fun `setUsbDebugging fails when permission is missing`() {
        val controller = UsbDebugController(
            settingsAccess = FakeSettingsAccess(permissionGranted = false),
        )

        val result = controller.setUsbDebugging(enabled = true)

        assertTrue(result is ToggleResult.Failure)
        assertEquals(
            "WRITE_SECURE_SETTINGS がありません。USB 接続中に adb で権限付与してください。",
            (result as ToggleResult.Failure).message,
        )
    }

    @Test
    fun `setUsbDebugging writes 1 when enabling with permission`() {
        val access = FakeSettingsAccess(permissionGranted = true)
        val controller = UsbDebugController(
            settingsAccess = access,
        )

        val result = controller.setUsbDebugging(enabled = true)

        assertTrue(result is ToggleResult.Success)
        assertEquals(1, access.lastWrittenValue)
    }

    @Test
    fun `setWifiDebugging fails when permission is missing`() {
        val access = FakeSettingsAccess(permissionGranted = false)
        val controller = UsbDebugController(settingsAccess = access)

        val result = controller.setWifiDebugging(enabled = true)

        assertTrue(result is ToggleResult.Failure)
        assertEquals(
            "WRITE_SECURE_SETTINGS がありません。USB 接続中に adb で権限付与してください。",
            (result as ToggleResult.Failure).message,
        )
        assertNull(access.lastWrittenWifiValue)
    }

    @Test
    fun `setWifiDebugging writes 1 when enabling with permission`() {
        val access = FakeSettingsAccess(permissionGranted = true)
        val controller = UsbDebugController(settingsAccess = access)

        val result = controller.setWifiDebugging(enabled = true)

        assertTrue(result is ToggleResult.Success)
        assertEquals("ワイヤレスデバッグを ON に切り替えました。", (result as ToggleResult.Success).message)
        assertEquals(1, access.lastWrittenWifiValue)
        assertNull(access.lastWrittenValue)
    }

    @Test
    fun `setWifiDebugging writes 0 when disabling with permission`() {
        val access = FakeSettingsAccess(permissionGranted = true)
        val controller = UsbDebugController(settingsAccess = access)

        val result = controller.setWifiDebugging(enabled = false)

        assertTrue(result is ToggleResult.Success)
        assertEquals(0, access.lastWrittenWifiValue)
    }

    @Test
    fun `setWifiDebugging fails when write returns false`() {
        val access = FakeSettingsAccess(permissionGranted = true, wifiWriteSucceeds = false)
        val controller = UsbDebugController(settingsAccess = access)

        val result = controller.setWifiDebugging(enabled = true)

        assertTrue(result is ToggleResult.Failure)
        assertEquals("adb_wifi_enabled の更新に失敗しました。", (result as ToggleResult.Failure).message)
    }

    @Test
    fun `setWifiDebugging fails when write throws`() {
        val access = FakeSettingsAccess(
            permissionGranted = true,
            wifiWriteError = SecurityException("denied"),
        )
        val controller = UsbDebugController(settingsAccess = access)

        val result = controller.setWifiDebugging(enabled = true)

        assertTrue(result is ToggleResult.Failure)
        result as ToggleResult.Failure
        assertEquals("ワイヤレスデバッグ切替に失敗しました: denied", result.message)
        assertTrue(result.cause is SecurityException)
    }

    @Test
    fun `loadStatus includes wifi readback when permission granted`() {
        val access = FakeSettingsAccess(permissionGranted = true).apply {
            lastWrittenValue = 1
            lastWrittenWifiValue = 0
        }
        val controller = UsbDebugController(settingsAccess = access)

        val status = controller.loadStatus()

        assertTrue(status.hasWriteSecureSettingsPermission)
        assertEquals(1, status.adbEnabledReadback)
        assertEquals(0, status.adbWifiEnabledReadback)
        assertTrue(status.note.contains("ADB_ENABLED の読み取り値は 1 です。"))
        assertTrue(status.note.contains("adb_wifi_enabled の読み取り値は 0 です。"))
    }

    @Test
    fun `loadStatus reports wifi read failure when readback is null`() {
        val access = FakeSettingsAccess(permissionGranted = true).apply { lastWrittenValue = 1 }
        val controller = UsbDebugController(settingsAccess = access)

        val status = controller.loadStatus()

        assertNull(status.adbWifiEnabledReadback)
        assertTrue(status.note.contains("adb_wifi_enabled の読み取りに失敗しました。"))
    }

    @Test
    fun `loadStatus skips readback when permission is missing`() {
        val access = FakeSettingsAccess(permissionGranted = false).apply {
            lastWrittenValue = 1
            lastWrittenWifiValue = 1
        }
        val controller = UsbDebugController(settingsAccess = access)

        val status = controller.loadStatus()

        assertNull(status.adbEnabledReadback)
        assertNull(status.adbWifiEnabledReadback)
        assertEquals("権限未付与です。adb で WRITE_SECURE_SETTINGS を付与してください。", status.note)
    }

    @Test
    fun `resolveAdbEnabled returns 1 when settings value is 1`() {
        val controller = UsbDebugController(FakeSettingsAccess(permissionGranted = true))

        assertEquals(1, controller.resolveAdbEnabled(settingsValue = 1, usbAdbFunctionActive = null))
    }

    @Test
    fun `resolveAdbEnabled returns 1 when settings value is concealed but usb adb is active`() {
        val controller = UsbDebugController(FakeSettingsAccess(permissionGranted = true))

        assertEquals(1, controller.resolveAdbEnabled(settingsValue = 0, usbAdbFunctionActive = true))
    }

    @Test
    fun `resolveAdbEnabled returns settings value when usb adb is inactive or unknown`() {
        val controller = UsbDebugController(FakeSettingsAccess(permissionGranted = true))

        assertEquals(0, controller.resolveAdbEnabled(settingsValue = 0, usbAdbFunctionActive = false))
        assertEquals(0, controller.resolveAdbEnabled(settingsValue = 0, usbAdbFunctionActive = null))
        assertNull(controller.resolveAdbEnabled(settingsValue = null, usbAdbFunctionActive = null))
    }

    @Test
    fun `loadStatus treats usb debugging as enabled when usb state reports adb`() {
        val access = FakeSettingsAccess(permissionGranted = true, usbAdbFunctionActive = true).apply {
            lastWrittenValue = 0
        }
        val controller = UsbDebugController(settingsAccess = access)

        val status = controller.loadStatus()

        assertEquals(1, status.adbEnabledReadback)
    }
}

private class FakeSettingsAccess(
    private val permissionGranted: Boolean,
    private val wifiWriteSucceeds: Boolean = true,
    private val wifiWriteError: Throwable? = null,
    private val usbAdbFunctionActive: Boolean? = null,
) : UsbDebugSettingsAccess {
    var lastWrittenValue: Int? = null
    var lastWrittenWifiValue: Int? = null

    override fun hasWriteSecureSettingsPermission(): Boolean = permissionGranted

    override fun readAdbEnabledOrNull(): Int? = lastWrittenValue

    override fun readAdbWifiEnabledOrNull(): Int? = lastWrittenWifiValue

    override fun readUsbAdbFunctionActiveOrNull(): Boolean? = usbAdbFunctionActive

    override fun writeAdbEnabled(value: Int): Boolean {
        lastWrittenValue = value
        return true
    }

    override fun writeAdbWifiEnabled(value: Int): Boolean {
        wifiWriteError?.let { throw it }
        if (wifiWriteSucceeds) {
            lastWrittenWifiValue = value
        }
        return wifiWriteSucceeds
    }
}
