package com.onishi.androidusbdebugmode

class UsbDebugTileService : DebugToggleTileService() {
    override val labelRes: Int = R.string.qs_tile_label
    override val pending: PendingToggleState = PendingToggles.usb

    override fun observedReadback(status: UsbDebugStatus): Int? = status.adbEnabledReadback

    override fun applyEnabled(enabled: Boolean): ToggleResult = controller.setUsbDebugging(enabled)
}
