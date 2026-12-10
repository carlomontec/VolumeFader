package com.carlomontec.volumefader.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

class AudioVolumeManager(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    val maxVolume: Int
        get() = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

    val currentVolume: Int
        get() = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)

    /**
     * Sets the music stream volume step. If showUi is true, displays the system volume panel.
     */
    fun setVolume(volumeStep: Int, showUi: Boolean = false) {
        val safeVolume = volumeStep.coerceIn(0, maxVolume)
        val flags = if (showUi) {
            AudioManager.FLAG_SHOW_UI
        } else {
            AudioManager.FLAG_REMOVE_SOUND_AND_VIBRATE
        }
        audioManager.setStreamVolume(
            AudioManager.STREAM_MUSIC,
            safeVolume,
            flags
        )
    }

    /**
     * Tests stepping volume down by 1 unit with system UI visible for visual confirmation.
     */
    fun testStepDown(): Int {
        val target = (currentVolume - 1).coerceAtLeast(0)
        setVolume(target, showUi = true)
        return target
    }

    /**
     * Tests stepping volume up by 1 unit with system UI visible for visual confirmation.
     */
    fun testStepUp(): Int {
        val target = (currentVolume + 1).coerceAtMost(maxVolume)
        setVolume(target, showUi = true)
        return target
    }

    /**
     * Computes the target integer volume step for a given start volume and curve factor [0.0..1.0].
     */
    fun computeVolumeStep(startVolume: Int, factor: Float): Int {
        return (startVolume * factor.coerceIn(0.0f, 1.0f)).roundToInt().coerceIn(0, maxVolume)
    }

    /**
     * Scales volume to a target float fraction [0.0..1.0] of a baseline starting volume.
     */
    fun setVolumeFraction(initialVolume: Int, factor: Float) {
        setVolume(computeVolumeStep(initialVolume, factor), showUi = false)
    }

    /**
     * Observes STREAM_MUSIC volume changes from hardware buttons or external apps.
     */
    fun observeMusicVolume(): Flow<Int> = callbackFlow {
        trySend(currentVolume)

        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(currentVolume)
            }
        }
        appContext.contentResolver.registerContentObserver(
            Settings.System.CONTENT_URI,
            true,
            observer
        )

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                trySend(currentVolume)
            }
        }
        val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
        ContextCompat.registerReceiver(
            appContext,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )

        awaitClose {
            appContext.contentResolver.unregisterContentObserver(observer)
            appContext.unregisterReceiver(receiver)
        }
    }.distinctUntilChanged()
}
