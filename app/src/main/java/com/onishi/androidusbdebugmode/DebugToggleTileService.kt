package com.onishi.androidusbdebugmode

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** USB デバッグ／ワイヤレスデバッグのクイック設定タイル共通処理。 */
abstract class DebugToggleTileService : TileService() {
    protected val controller: UsbDebugController by lazy {
        UsbDebugController(AndroidUsbDebugSettingsAccess(applicationContext))
    }

    private val watcher: DebugStateWatcher by lazy {
        DebugStateWatcher(applicationContext) { refreshTile() }
    }

    protected abstract val labelRes: Int
    protected abstract val pending: PendingToggleState

    protected abstract fun observedReadback(status: UsbDebugStatus): Int?

    protected abstract fun applyEnabled(enabled: Boolean): ToggleResult

    override fun onStartListening() {
        super.onStartListening()
        watcher.start()
        refreshTile()
    }

    override fun onStopListening() {
        watcher.stop()
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()

        val status = controller.loadStatus()
        if (!status.hasWriteSecureSettingsPermission) {
            refreshTile()
            return
        }

        // 反映待ちの間に連打しても、画面に出ている状態を基準に切り替える
        val shownEnabled = pending.resolve(observed = observedReadback(status) == 1)
        val nextEnabled = !shownEnabled
        when (applyEnabled(nextEnabled)) {
            is ToggleResult.Success -> {
                pending.start(target = nextEnabled)
                watcher.scheduleRecheck()
            }
            is ToggleResult.Failure -> pending.clear()
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val status = controller.loadStatus()
        val hasPermission = status.hasWriteSecureSettingsPermission
        val enabled = hasPermission && pending.resolve(observed = observedReadback(status) == 1)

        tile.label = getString(labelRes)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                !hasPermission -> getString(R.string.qs_tile_permission_missing)
                enabled -> getString(R.string.qs_tile_enabled)
                else -> getString(R.string.qs_tile_disabled)
            }
        }
        tile.state = when {
            !hasPermission -> Tile.STATE_UNAVAILABLE
            enabled -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        tile.updateTile()
    }
}
