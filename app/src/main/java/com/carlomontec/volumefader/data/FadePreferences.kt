package com.carlomontec.volumefader.data

import android.content.Context
import com.carlomontec.volumefader.audio.FadeCurve

data class SavedFadeSettings(
    val fadeMinutes: Int = 30,
    val holdMinutes: Int = 3,
    val isSleepMode: Boolean = false,
    val curve: FadeCurve = FadeCurve.LINEAR,
    val restoreVolumeAfterPause: Boolean = true
)

class FadePreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun load(): SavedFadeSettings {
        val fadeMinutes = prefs.getInt(KEY_FADE_MINUTES, 30).coerceIn(1, 60)
        val holdMinutes = prefs.getInt(KEY_HOLD_MINUTES, 3).let {
            if (it in listOf(1, 3, 10)) it else 3
        }
        val isSleepMode = prefs.getBoolean(KEY_SLEEP_MODE, false)
        val curveName = prefs.getString(KEY_CURVE, FadeCurve.LINEAR.name) ?: FadeCurve.LINEAR.name
        val curve = runCatching { FadeCurve.valueOf(curveName) }.getOrDefault(FadeCurve.LINEAR)
        val restoreVolume = prefs.getBoolean(KEY_RESTORE_VOLUME, true)

        return SavedFadeSettings(
            fadeMinutes = fadeMinutes,
            holdMinutes = holdMinutes,
            isSleepMode = isSleepMode,
            curve = curve,
            restoreVolumeAfterPause = restoreVolume
        )
    }

    fun save(settings: SavedFadeSettings) {
        prefs.edit()
            .putInt(KEY_FADE_MINUTES, settings.fadeMinutes.coerceIn(1, 60))
            .putInt(KEY_HOLD_MINUTES, settings.holdMinutes)
            .putBoolean(KEY_SLEEP_MODE, settings.isSleepMode)
            .putString(KEY_CURVE, settings.curve.name)
            .putBoolean(KEY_RESTORE_VOLUME, settings.restoreVolumeAfterPause)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "volumefader_prefs"
        const val KEY_FADE_MINUTES = "fade_minutes"
        const val KEY_HOLD_MINUTES = "hold_minutes"
        const val KEY_SLEEP_MODE = "sleep_mode"
        const val KEY_CURVE = "fade_curve"
        const val KEY_RESTORE_VOLUME = "restore_volume_after_pause"
    }
}
