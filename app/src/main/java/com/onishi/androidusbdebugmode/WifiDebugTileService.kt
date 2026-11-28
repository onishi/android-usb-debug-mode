package com.onishi.androidusbdebugmode

class WifiDebugTileService : DebugToggleTileService() {
    override val labelRes: Int = R.string.qs_wifi_tile_label
    override val pending: PendingToggleState = PendingToggles.wifi

    override fun observedReadback(status: UsbDebugStatus): Int? = status.adbWifiEnabledReadback

    override fun applyEnabled(enabled: Boolean): ToggleResult = controller.setWifiDebugging(enabled)
}
