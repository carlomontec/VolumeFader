package com.carlomontec.volumefader.model

import com.carlomontec.volumefader.audio.FadeCurve

enum class FadePhase {
    HOLDING,
    FADING
}

data class FadeConfig(
    val durationMinutes: Int = 30,
    val holdMinutes: Int = 3,
    val curve: FadeCurve = FadeCurve.LINEAR,
    val pauseMediaOnFinish: Boolean = true
)

sealed interface FadeStatus {
    data object Idle : FadeStatus
    data class Running(
        val phase: FadePhase,
        val phaseTotalDurationMs: Long,
        val phaseRemainingMs: Long,
        val totalDurationMs: Long,
        val totalRemainingMs: Long,
        val fadeDurationMinutes: Int,
        val currentVolumeStep: Int,
        val maxVolumeStep: Int,
        val targetVolumePercent: Float
    ) : FadeStatus
    data object Completed : FadeStatus
}
