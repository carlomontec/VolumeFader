package com.carlomontec.volumefader.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import java.util.Locale
import androidx.core.app.NotificationCompat
import com.carlomontec.volumefader.MainActivity
import com.carlomontec.volumefader.R
import com.carlomontec.volumefader.audio.AudioVolumeManager
import com.carlomontec.volumefader.audio.FadeCurve
import com.carlomontec.volumefader.audio.MediaPlaybackController
import com.carlomontec.volumefader.model.FadePhase
import com.carlomontec.volumefader.model.FadeStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class VolumeFadeService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())
    private var fadeJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private lateinit var audioManager: AudioVolumeManager
    private lateinit var mediaController: MediaPlaybackController
    private lateinit var notificationManager: NotificationManager

    private var endTimeMs: Long = 0L
    private var holdEndTimeMs: Long = 0L
    private var totalDurationMs: Long = 0L
    private var fadeDurationMs: Long = 0L
    private var fadeDurationMinutes: Int = 30
    private var fadeStarted: Boolean = false
    private var segmentStartTimeMs: Long = 0L
    private var segmentStartVolume: Int = 0
    private var lastSetVolume: Int = 0
    private var volumeToRestore: Int = 0
    private var curve: FadeCurve = FadeCurve.LINEAR
    private var pauseMediaOnFinish: Boolean = true
    private var restoreVolumeAfterPause: Boolean = true

    companion object {
        const val CHANNEL_ID = "volume_fade_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.carlomontec.volumefader.ACTION_START"
        const val ACTION_STOP = "com.carlomontec.volumefader.ACTION_STOP"
        const val ACTION_EXTEND_5M = "com.carlomontec.volumefader.ACTION_EXTEND_5M"

        const val EXTRA_DURATION_MINUTES = "extra_duration_minutes"
        const val EXTRA_HOLD_MINUTES = "extra_hold_minutes"
        const val EXTRA_CURVE = "extra_curve"
        const val EXTRA_PAUSE_ON_FINISH = "extra_pause_on_finish"
        const val EXTRA_RESTORE_VOLUME = "extra_restore_volume"

        private val _statusFlow = MutableStateFlow<FadeStatus>(FadeStatus.Idle)
        val statusFlow: StateFlow<FadeStatus> = _statusFlow.asStateFlow()

        fun startIntent(
            context: Context,
            durationMinutes: Int,
            holdMinutes: Int = 3,
            curve: FadeCurve,
            pauseOnFinish: Boolean,
            restoreVolumeAfterPause: Boolean = true
        ): Intent {
            return Intent(context, VolumeFadeService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DURATION_MINUTES, durationMinutes)
                putExtra(EXTRA_HOLD_MINUTES, holdMinutes)
                putExtra(EXTRA_CURVE, curve.name)
                putExtra(EXTRA_PAUSE_ON_FINISH, pauseOnFinish)
                putExtra(EXTRA_RESTORE_VOLUME, restoreVolumeAfterPause)
            }
        }

        fun stopIntent(context: Context): Intent {
            return Intent(context, VolumeFadeService::class.java).apply {
                action = ACTION_STOP
            }
        }

        fun extendIntent(context: Context): Intent {
            return Intent(context, VolumeFadeService::class.java).apply {
                action = ACTION_EXTEND_5M
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = AudioVolumeManager(this)
        mediaController = MediaPlaybackController(this)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()

        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "VolumeFader::FadeTimerWakeLock"
        ).apply {
            setReferenceCounted(false)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val durationMinutes = intent.getIntExtra(EXTRA_DURATION_MINUTES, 30)
                val holdMinutes = intent.getIntExtra(EXTRA_HOLD_MINUTES, 3).coerceAtLeast(0)
                val curveName = intent.getStringExtra(EXTRA_CURVE) ?: FadeCurve.LINEAR.name
                curve = runCatching { FadeCurve.valueOf(curveName) }.getOrDefault(FadeCurve.LINEAR)
                pauseMediaOnFinish = intent.getBooleanExtra(EXTRA_PAUSE_ON_FINISH, true)
                restoreVolumeAfterPause = intent.getBooleanExtra(EXTRA_RESTORE_VOLUME, true)

                startFade(durationMinutes, holdMinutes)
            }
            ACTION_STOP -> {
                stopFade()
            }
            ACTION_EXTEND_5M -> {
                extendDuration(5 * 60 * 1000L)
            }
        }
        return START_NOT_STICKY
    }

    private fun startFade(fadeMinutes: Int, holdMinutes: Int) {
        fadeJob?.cancel()

        val nowMs = SystemClock.elapsedRealtime()
        val initialVol = audioManager.currentVolume
        val holdDurationMs = holdMinutes * 60 * 1000L
        fadeDurationMinutes = fadeMinutes
        fadeDurationMs = fadeMinutes * 60 * 1000L
        totalDurationMs = holdDurationMs + fadeDurationMs
        holdEndTimeMs = nowMs + holdDurationMs
        endTimeMs = holdEndTimeMs + fadeDurationMs
        fadeStarted = holdDurationMs == 0L
        segmentStartTimeMs = if (fadeStarted) nowMs else holdEndTimeMs
        segmentStartVolume = initialVol
        lastSetVolume = initialVol
        volumeToRestore = initialVol

        wakeLock?.acquire(totalDurationMs + 60_000L)

        val initialPhase = if (fadeStarted) FadePhase.FADING else FadePhase.HOLDING
        val initialPhaseDuration = if (fadeStarted) fadeDurationMs else holdDurationMs
        val initialNotification = buildNotification(initialPhase, initialPhaseDuration)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, initialNotification)
        }

        _statusFlow.value = FadeStatus.Running(
            phase = initialPhase,
            phaseTotalDurationMs = initialPhaseDuration,
            phaseRemainingMs = initialPhaseDuration,
            totalDurationMs = totalDurationMs,
            totalRemainingMs = totalDurationMs,
            fadeDurationMinutes = fadeDurationMinutes,
            currentVolumeStep = initialVol,
            maxVolumeStep = audioManager.maxVolume,
            targetVolumePercent = 1.0f
        )

        fadeJob = serviceScope.launch {
            val updateIntervalMs = 1000L
            while (isActive) {
                val tickNowMs = SystemClock.elapsedRealtime()
                if (tickNowMs >= endTimeMs) break

                if (tickNowMs < holdEndTimeMs) {
                    val actualVol = audioManager.currentVolume
                    segmentStartVolume = actualVol
                    lastSetVolume = actualVol
                    volumeToRestore = actualVol

                    val phaseRem = (holdEndTimeMs - tickNowMs).coerceAtLeast(0L)
                    val totalRem = (endTimeMs - tickNowMs).coerceAtLeast(0L)
                    _statusFlow.value = FadeStatus.Running(
                        phase = FadePhase.HOLDING,
                        phaseTotalDurationMs = holdDurationMs,
                        phaseRemainingMs = phaseRem,
                        totalDurationMs = totalDurationMs,
                        totalRemainingMs = totalRem,
                        fadeDurationMinutes = fadeDurationMinutes,
                        currentVolumeStep = actualVol,
                        maxVolumeStep = audioManager.maxVolume,
                        targetVolumePercent = 1.0f
                    )
                    notificationManager.notify(NOTIFICATION_ID, buildNotification(FadePhase.HOLDING, phaseRem))
                } else {
                    val actualVolume = audioManager.currentVolume
                    if (!fadeStarted) {
                        fadeStarted = true
                        segmentStartTimeMs = tickNowMs
                        segmentStartVolume = actualVolume
                        lastSetVolume = actualVolume
                    } else if (actualVolume != lastSetVolume) {
                        // Option 1: Re-anchor fade from the user's new volume to reach 0 at the same endTimeMs.
                        segmentStartTimeMs = tickNowMs
                        segmentStartVolume = actualVolume
                        lastSetVolume = actualVolume
                    }

                    val segmentDurationMs = (endTimeMs - segmentStartTimeMs).coerceAtLeast(1L)
                    val segmentElapsedMs = (tickNowMs - segmentStartTimeMs).coerceAtLeast(0L)
                    val progress = (segmentElapsedMs.toFloat() / segmentDurationMs).coerceIn(0.0f, 1.0f)
                    val factor = curve.calculateVolumeFactor(progress)
                    val targetStep = audioManager.computeVolumeStep(segmentStartVolume, factor)

                    if (targetStep != lastSetVolume) {
                        audioManager.setVolume(targetStep, showUi = false)
                        lastSetVolume = targetStep
                    }

                    val remainingMs = (endTimeMs - tickNowMs).coerceAtLeast(0L)
                    _statusFlow.value = FadeStatus.Running(
                        phase = FadePhase.FADING,
                        phaseTotalDurationMs = fadeDurationMs,
                        phaseRemainingMs = remainingMs,
                        totalDurationMs = totalDurationMs,
                        totalRemainingMs = remainingMs,
                        fadeDurationMinutes = fadeDurationMinutes,
                        currentVolumeStep = audioManager.currentVolume,
                        maxVolumeStep = audioManager.maxVolume,
                        targetVolumePercent = factor
                    )

                    notificationManager.notify(NOTIFICATION_ID, buildNotification(FadePhase.FADING, remainingMs))
                }
                delay(updateIntervalMs)
            }

            // Fade completed
            audioManager.setVolume(0)
            if (pauseMediaOnFinish) {
                mediaController.pausePlayback()
                if (restoreVolumeAfterPause && volumeToRestore > 0) {
                    delay(2500L)
                    if (isActive) {
                        audioManager.setVolume(volumeToRestore, showUi = false)
                    }
                }
            }
            _statusFlow.value = FadeStatus.Completed
            stopSelf()
        }
    }

    private fun extendDuration(extraMs: Long) {
        val nowMs = SystemClock.elapsedRealtime()
        endTimeMs += extraMs
        totalDurationMs += extraMs
        fadeDurationMs += extraMs
        fadeDurationMinutes = (fadeDurationMs / 60_000L).toInt().coerceAtLeast(1)

        if (fadeStarted) {
            segmentStartTimeMs = nowMs
            segmentStartVolume = audioManager.currentVolume
            lastSetVolume = segmentStartVolume
        }

        val currentPhase = if (nowMs < holdEndTimeMs) FadePhase.HOLDING else FadePhase.FADING
        val phaseRemainingMs = if (currentPhase == FadePhase.HOLDING) {
            (holdEndTimeMs - nowMs).coerceAtLeast(0L)
        } else {
            (endTimeMs - nowMs).coerceAtLeast(0L)
        }
        val totalRemainingMs = (endTimeMs - nowMs).coerceAtLeast(0L)
        wakeLock?.acquire(totalRemainingMs + 60_000L)
        notificationManager.notify(NOTIFICATION_ID, buildNotification(currentPhase, phaseRemainingMs))
    }

    private fun stopFade() {
        fadeJob?.cancel()
        _statusFlow.value = FadeStatus.Idle
        stopSelf()
    }

    private fun buildNotification(phase: FadePhase, remainingMs: Long): Notification {
        val totalSecs = (remainingMs / 1000).coerceAtLeast(0)
        val minutes = totalSecs / 60
        val seconds = totalSecs % 60
        val timeString = String.format(Locale.US, "%02d:%02d", minutes, seconds)
        val title = if (phase == FadePhase.HOLDING) {
            "Holding volume before fade"
        } else {
            "Fading volume to sleep"
        }

        val activityIntent = Intent(this, MainActivity::class.java).let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }

        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent(this),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val extendPendingIntent = PendingIntent.getService(
            this,
            2,
            extendIntent(this),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText("Remaining: $timeString • Vol: ${audioManager.currentVolume}/${audioManager.maxVolume}")
            .setSmallIcon(R.drawable.ic_notification_fade)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(activityIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", stopPendingIntent)
            .addAction(android.R.drawable.ic_input_add, "+5 min", extendPendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        fadeJob?.cancel()
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }
        _statusFlow.value = FadeStatus.Idle
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
