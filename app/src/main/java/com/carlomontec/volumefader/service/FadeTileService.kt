package com.carlomontec.volumefader.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.carlomontec.volumefader.R
import com.carlomontec.volumefader.data.FadePreferences
import com.carlomontec.volumefader.model.FadePhase
import com.carlomontec.volumefader.model.FadeStatus

class FadeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val currentStatus = VolumeFadeService.statusFlow.value
        if (currentStatus is FadeStatus.Running) {
            startService(VolumeFadeService.stopIntent(this))
            updateTileState(active = false, subtitle = idleSubtitle())
        } else {
            val saved = FadePreferences(this).load()
            val intent = VolumeFadeService.startIntent(
                context = this,
                durationMinutes = saved.fadeMinutes,
                holdMinutes = saved.holdMinutes,
                curve = saved.curve,
                pauseOnFinish = true,
                restoreVolumeAfterPause = saved.restoreVolumeAfterPause
            )
            ContextCompat.startForegroundService(this, intent)
            val activeSub = if (saved.holdMinutes > 0) "holding" else "fading"
            updateTileState(active = true, subtitle = activeSub)
        }
    }

    private fun refreshTile() {
        val status = VolumeFadeService.statusFlow.value
        if (status is FadeStatus.Running) {
            val sub = if (status.phase == FadePhase.HOLDING) "holding" else "fading"
            updateTileState(active = true, subtitle = sub)
        } else {
            updateTileState(active = false, subtitle = idleSubtitle())
        }
    }

    private fun idleSubtitle(): String {
        val saved = FadePreferences(this).load()
        return "${saved.holdMinutes}m + ${saved.fadeMinutes}m"
    }

    private fun updateTileState(active: Boolean, subtitle: String) {
        val tile = qsTile ?: return
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.app_name)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitle
        }
        tile.updateTile()
    }
}
