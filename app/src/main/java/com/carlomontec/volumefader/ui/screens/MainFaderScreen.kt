package com.carlomontec.volumefader.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.carlomontec.volumefader.audio.AudioVolumeManager
import com.carlomontec.volumefader.audio.FadeCurve
import com.carlomontec.volumefader.data.FadePreferences
import com.carlomontec.volumefader.data.SavedFadeSettings
import com.carlomontec.volumefader.model.FadePhase
import com.carlomontec.volumefader.model.FadeStatus
import com.carlomontec.volumefader.service.VolumeFadeService
import com.carlomontec.volumefader.ui.theme.Iosevka
import com.carlomontec.volumefader.ui.theme.OledBlack
import com.carlomontec.volumefader.ui.theme.OledBorder
import com.carlomontec.volumefader.ui.theme.OledButtonBg
import com.carlomontec.volumefader.ui.theme.OledRingFade
import com.carlomontec.volumefader.ui.theme.OledRingHold
import com.carlomontec.volumefader.ui.theme.OledTextMuted
import com.carlomontec.volumefader.ui.theme.OledTextPrimary
import com.carlomontec.volumefader.ui.theme.OledTextSecondary
import com.carlomontec.volumefader.ui.theme.OledTrack
import com.carlomontec.volumefader.ui.theme.SleepBorder
import com.carlomontec.volumefader.ui.theme.SleepButtonBg
import com.carlomontec.volumefader.ui.theme.SleepRingFade
import com.carlomontec.volumefader.ui.theme.SleepRingHold
import com.carlomontec.volumefader.ui.theme.SleepTextMuted
import com.carlomontec.volumefader.ui.theme.SleepTextPrimary
import com.carlomontec.volumefader.ui.theme.SleepTextSecondary
import com.carlomontec.volumefader.ui.theme.SleepTrack
import com.carlomontec.volumefader.ui.theme.VolumeFaderTheme
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val HOLD_OPTIONS = listOf(1, 3, 10)

@Composable
fun MainFaderScreen(
    onStartFade: (
        fadeMinutes: Int,
        holdMinutes: Int,
        curve: FadeCurve,
        pauseOnFinish: Boolean,
        restoreVolumeAfterPause: Boolean
    ) -> Unit,
    onStopFade: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val audioVolumeManager = remember { AudioVolumeManager(context) }
    val fadePreferences = remember { FadePreferences(context) }
    val status by VolumeFadeService.statusFlow.collectAsState()
    val currentDeviceVol by remember(audioVolumeManager) {
        audioVolumeManager.observeMusicVolume()
    }.collectAsState(initial = audioVolumeManager.currentVolume)

    var settings by remember { mutableStateOf(fadePreferences.load()) }
    var showAdvancedSheet by remember { mutableStateOf(false) }
    var isBatteryUnrestricted by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isBatteryUnrestricted = isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(settings.isSleepMode) {
        val window = context.findActivity()?.window
        if (window != null) {
            val params = window.attributes
            params.screenBrightness = if (settings.isSleepMode) {
                0.01f
            } else {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            window.attributes = params
        }
        onDispose {
            if (window != null) {
                val params = window.attributes
                params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = params
            }
        }
    }

    fun updateSettings(transform: (SavedFadeSettings) -> SavedFadeSettings) {
        val updated = transform(settings)
        settings = updated
        fadePreferences.save(updated)
    }

    MainFaderContent(
        status = status,
        currentDeviceVol = currentDeviceVol,
        maxVolume = audioVolumeManager.maxVolume,
        fadeMinutes = settings.fadeMinutes,
        holdMinutes = settings.holdMinutes,
        isSleepMode = settings.isSleepMode,
        selectedCurve = settings.curve,
        restoreVolumeAfterPause = settings.restoreVolumeAfterPause,
        isBatteryUnrestricted = isBatteryUnrestricted,
        showAdvancedSheet = showAdvancedSheet,
        onOpenAdvancedSheet = { showAdvancedSheet = true },
        onDismissAdvancedSheet = { showAdvancedSheet = false },
        onToggleSleepMode = { updateSettings { it.copy(isSleepMode = !it.isSleepMode) } },
        onFadeMinutesChange = { mins -> updateSettings { it.copy(fadeMinutes = mins.coerceIn(1, 60)) } },
        onSelectHold = { mins -> updateSettings { it.copy(holdMinutes = mins) } },
        onSelectCurve = { curve -> updateSettings { it.copy(curve = curve) } },
        onToggleRestoreVolume = {
            updateSettings { it.copy(restoreVolumeAfterPause = !it.restoreVolumeAfterPause) }
        },
        onOpenBatterySettings = {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            )
            context.startActivity(intent)
        },
        onStartFade = {
            onStartFade(
                settings.fadeMinutes,
                settings.holdMinutes,
                settings.curve,
                true,
                settings.restoreVolumeAfterPause
            )
        },
        onStopFade = onStopFade
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainFaderContent(
    status: FadeStatus,
    currentDeviceVol: Int,
    maxVolume: Int,
    fadeMinutes: Int,
    holdMinutes: Int,
    isSleepMode: Boolean,
    selectedCurve: FadeCurve,
    restoreVolumeAfterPause: Boolean,
    isBatteryUnrestricted: Boolean,
    showAdvancedSheet: Boolean,
    onOpenAdvancedSheet: () -> Unit,
    onDismissAdvancedSheet: () -> Unit,
    onToggleSleepMode: () -> Unit,
    onFadeMinutesChange: (Int) -> Unit,
    onSelectHold: (Int) -> Unit,
    onSelectCurve: (FadeCurve) -> Unit,
    onToggleRestoreVolume: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onStartFade: () -> Unit,
    onStopFade: () -> Unit
) {
    val running = status as? FadeStatus.Running
    val isRunning = running != null
    val displayedVol = running?.currentVolumeStep ?: currentDeviceVol

    val textPrimary = if (isSleepMode) SleepTextPrimary else OledTextPrimary
    val textSecondary = if (isSleepMode) SleepTextSecondary else OledTextSecondary
    val textMuted = if (isSleepMode) SleepTextMuted else OledTextMuted
    val ringHold = if (isSleepMode) SleepRingHold else OledRingHold
    val ringFade = if (isSleepMode) SleepRingFade else OledRingFade
    val trackColor = if (isSleepMode) SleepTrack else OledTrack
    val borderColor = if (isSleepMode) SleepBorder else OledBorder
    val buttonBg = if (isSleepMode) SleepButtonBg else OledButtonBg

    val haptic = LocalHapticFeedback.current
    val latestFadeMinutes by rememberUpdatedState(fadeMinutes)
    val latestOnFadeMinutesChange by rememberUpdatedState(onFadeMinutesChange)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .systemBarsPadding()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top status, Sleep Mode toggle & Advanced Settings button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "vol $displayedVol/$maxVolume",
                fontFamily = Iosevka,
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp,
                color = textSecondary
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSleepMode) buttonBg else OledBlack)
                        .border(
                            width = 1.dp,
                            color = if (isSleepMode) borderColor else trackColor,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable(onClick = onToggleSleepMode)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isSleepMode) "sleep: on" else "sleep: off",
                        fontFamily = Iosevka,
                        fontWeight = FontWeight.Normal,
                        fontSize = 13.sp,
                        color = if (isSleepMode) textPrimary else textSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(OledBlack)
                        .border(
                            width = 1.dp,
                            color = trackColor,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable(onClick = onOpenAdvancedSheet)
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "...",
                            fontFamily = Iosevka,
                            fontWeight = FontWeight.Normal,
                            fontSize = 13.sp,
                            color = textSecondary
                        )
                        if (!isBatteryUnrestricted) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(ringFade)
                            )
                        }
                    }
                }
            }
        }

        // Center rotary circular slider (Idle) / circumference countdown (Running)
        val remainingFraction = if (running != null) {
            if (running.phaseTotalDurationMs > 0L) {
                (running.phaseRemainingMs.toFloat() / running.phaseTotalDurationMs.toFloat()).coerceIn(0f, 1f)
            } else {
                1f
            }
        } else {
            (fadeMinutes / 60f).coerceIn(1f / 60f, 1f)
        }
        val ringColor = when (running?.phase) {
            FadePhase.HOLDING -> ringHold
            FadePhase.FADING -> ringFade
            null -> ringFade
        }

        val rotaryModifier = if (!isRunning) {
            Modifier
                .size(272.dp)
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        val mins = positionToMinutes(pos, size)
                        if (mins != latestFadeMinutes) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnFadeMinutesChange(mins)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val mins = positionToMinutes(change.position, size)
                        if (mins != latestFadeMinutes) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnFadeMinutesChange(mins)
                        }
                    }
                }
        } else {
            Modifier.size(272.dp)
        }

        Box(
            modifier = rotaryModifier,
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = 2.5.dp.toPx()
                val handleRadiusPx = if (isRunning) 4.dp.toPx() else 7.dp.toPx()
                val haloRadiusPx = 14.dp.toPx()
                val inset = strokePx / 2f + haloRadiusPx
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val topLeft = Offset(inset, inset)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx)
                )

                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * remainingFraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                val angleRad = -PI / 2.0 + 2.0 * PI * remainingFraction.toDouble()
                val radius = arcSize.width / 2f
                val centerX = size.width / 2f + (radius * cos(angleRad)).toFloat()
                val centerY = size.height / 2f + (radius * sin(angleRad)).toFloat()
                val handleCenter = Offset(centerX, centerY)

                if (!isRunning) {
                    drawCircle(
                        color = ringColor.copy(alpha = 0.15f),
                        radius = haloRadiusPx,
                        center = handleCenter
                    )
                }

                drawCircle(
                    color = if (remainingFraction > 0f) ringColor else borderColor,
                    radius = handleRadiusPx,
                    center = handleCenter
                )
            }

            if (running != null) {
                val remainingSecs = (running.phaseRemainingMs / 1000L).coerceAtLeast(0L)
                val mins = remainingSecs / 60L
                val secs = remainingSecs % 60L
                val subLabel = if (running.phase == FadePhase.HOLDING) {
                    "hold · ${running.fadeDurationMinutes}m next"
                } else {
                    "fading · ${running.currentVolumeStep}/${running.maxVolumeStep}"
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = String.format(Locale.US, "%02d:%02d", mins, secs),
                        fontFamily = Iosevka,
                        fontWeight = FontWeight.Light,
                        fontSize = 46.sp,
                        color = textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = subLabel,
                        fontFamily = Iosevka,
                        fontWeight = FontWeight.Normal,
                        fontSize = 14.sp,
                        color = textSecondary
                    )
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${fadeMinutes}m",
                        fontFamily = Iosevka,
                        fontWeight = FontWeight.Light,
                        fontSize = 48.sp,
                        color = textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "fade time",
                        fontFamily = Iosevka,
                        fontWeight = FontWeight.Normal,
                        fontSize = 14.sp,
                        color = textMuted
                    )
                }
            }
        }

        // Middle: Hold selector (1 / 3 / 10) when Idle, or quiet note when Running
        if (!isRunning) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "hold before fade (min)",
                    fontFamily = Iosevka,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    color = textSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HOLD_OPTIONS.forEach { mins ->
                        val selected = holdMinutes == mins
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .height(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) buttonBg else OledBlack)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) borderColor else trackColor,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectHold(mins) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$mins",
                                fontFamily = Iosevka,
                                fontWeight = FontWeight.Normal,
                                fontSize = 16.sp,
                                color = if (selected) textPrimary else textSecondary
                            )
                        }
                    }
                }
            }
        } else {
            Text(
                text = if (restoreVolumeAfterPause) "pauses + restores vol" else "pauses media at 0",
                fontFamily = Iosevka,
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp,
                color = textMuted
            )
        }

        // Bottom pill button
        Button(
            onClick = if (isRunning) onStopFade else onStartFade,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            shape = RoundedCornerShape(29.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = buttonBg,
                contentColor = textPrimary
            ),
            border = BorderStroke(1.dp, borderColor)
        ) {
            Text(
                text = if (isRunning) "stop" else "start",
                fontFamily = Iosevka,
                fontWeight = FontWeight.Normal,
                fontSize = 17.sp,
                color = textPrimary
            )
        }
    }

    if (showAdvancedSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissAdvancedSheet,
            sheetState = sheetState,
            containerColor = Color(0xFF0A0A0A),
            contentColor = textPrimary,
            dragHandle = null
        ) {
            AdvancedSettingsSheetContent(
                selectedCurve = selectedCurve,
                restoreVolumeAfterPause = restoreVolumeAfterPause,
                isBatteryUnrestricted = isBatteryUnrestricted,
                isRunning = isRunning,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                textMuted = textMuted,
                borderColor = borderColor,
                trackColor = trackColor,
                buttonBg = buttonBg,
                onSelectCurve = onSelectCurve,
                onToggleRestoreVolume = onToggleRestoreVolume,
                onOpenBatterySettings = onOpenBatterySettings
            )
        }
    }
}

@Composable
private fun AdvancedSettingsSheetContent(
    selectedCurve: FadeCurve,
    restoreVolumeAfterPause: Boolean,
    isBatteryUnrestricted: Boolean,
    isRunning: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    textMuted: Color,
    borderColor: Color,
    trackColor: Color,
    buttonBg: Color,
    onSelectCurve: (FadeCurve) -> Unit,
    onToggleRestoreVolume: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = "advanced",
            fontFamily = Iosevka,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            color = textPrimary
        )

        // 1. Fade Curve selector
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "fade curve",
                fontFamily = Iosevka,
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp,
                color = textSecondary
            )
            FadeCurve.entries.forEach { curve ->
                val selected = selectedCurve == curve
                val label = when (curve) {
                    FadeCurve.LINEAR -> "linear"
                    FadeCurve.LOGARITHMIC -> "perceptual (db)"
                    FadeCurve.EXPONENTIAL -> "exponential"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) buttonBg else OledBlack)
                        .border(
                            width = 1.dp,
                            color = if (selected) borderColor else trackColor,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable(enabled = !isRunning) { onSelectCurve(curve) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        fontFamily = Iosevka,
                        fontWeight = FontWeight.Normal,
                        fontSize = 14.sp,
                        color = if (selected) textPrimary else textSecondary
                    )
                    if (selected) {
                        Text(
                            text = "active",
                            fontFamily = Iosevka,
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.sp,
                            color = textMuted
                        )
                    }
                }
            }
        }

        // 2. Restore Volume After Pause toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(OledBlack)
                .border(1.dp, trackColor, RoundedCornerShape(12.dp))
                .clickable(enabled = !isRunning, onClick = onToggleRestoreVolume)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "restore volume after pause",
                    fontFamily = Iosevka,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    color = textPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "resets to starting vol 2.5s after 0",
                    fontFamily = Iosevka,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = textMuted
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = if (restoreVolumeAfterPause) "on" else "off",
                fontFamily = Iosevka,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                color = if (restoreVolumeAfterPause) textPrimary else textSecondary
            )
        }

        // 3. Background Battery Guard (for non-Pixel OEMs like Xiaomi/Oppo/OnePlus)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(OledBlack)
                .border(1.dp, trackColor, RoundedCornerShape(12.dp))
                .clickable(enabled = !isBatteryUnrestricted, onClick = onOpenBatterySettings)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "background battery",
                    fontFamily = Iosevka,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    color = textPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isBatteryUnrestricted) {
                        "unrestricted · safe overnight"
                    } else {
                        "restricted · tap to set unrestricted"
                    },
                    fontFamily = Iosevka,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = textMuted
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = if (isBatteryUnrestricted) "ok" else "fix",
                fontFamily = Iosevka,
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp,
                color = if (isBatteryUnrestricted) textSecondary else textPrimary
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

private fun positionToMinutes(pos: Offset, size: IntSize): Int {
    val cx = size.width / 2f
    val cy = size.height / 2f
    var deg = Math.toDegrees(atan2((pos.y - cy).toDouble(), (pos.x - cx).toDouble())) + 90.0
    if (deg < 0.0) deg += 360.0
    val raw = ((deg / 360.0) * 60.0).roundToInt()
    return (if (raw == 0) 60 else raw).coerceIn(1, 60)
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val powerManager = context.applicationContext.getSystemService(Context.POWER_SERVICE) as PowerManager
    return powerManager.isIgnoringBatteryOptimizations(context.packageName)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun MainFaderIdlePreview() {
    VolumeFaderTheme {
        MainFaderContent(
            status = FadeStatus.Idle,
            currentDeviceVol = 10,
            maxVolume = 25,
            fadeMinutes = 30,
            holdMinutes = 3,
            isSleepMode = false,
            selectedCurve = FadeCurve.LINEAR,
            restoreVolumeAfterPause = true,
            isBatteryUnrestricted = true,
            showAdvancedSheet = false,
            onOpenAdvancedSheet = {},
            onDismissAdvancedSheet = {},
            onToggleSleepMode = {},
            onFadeMinutesChange = {},
            onSelectHold = {},
            onSelectCurve = {},
            onToggleRestoreVolume = {},
            onOpenBatterySettings = {},
            onStartFade = {},
            onStopFade = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun MainFaderHoldPreview() {
    VolumeFaderTheme {
        MainFaderContent(
            status = FadeStatus.Running(
                phase = FadePhase.HOLDING,
                phaseTotalDurationMs = 180_000L,
                phaseRemainingMs = 162_000L,
                totalDurationMs = 1_980_000L,
                totalRemainingMs = 1_962_000L,
                fadeDurationMinutes = 30,
                currentVolumeStep = 10,
                maxVolumeStep = 25,
                targetVolumePercent = 1.0f
            ),
            currentDeviceVol = 10,
            maxVolume = 25,
            fadeMinutes = 30,
            holdMinutes = 3,
            isSleepMode = false,
            selectedCurve = FadeCurve.LINEAR,
            restoreVolumeAfterPause = true,
            isBatteryUnrestricted = true,
            showAdvancedSheet = false,
            onOpenAdvancedSheet = {},
            onDismissAdvancedSheet = {},
            onToggleSleepMode = {},
            onFadeMinutesChange = {},
            onSelectHold = {},
            onSelectCurve = {},
            onToggleRestoreVolume = {},
            onOpenBatterySettings = {},
            onStartFade = {},
            onStopFade = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun MainFaderFadingSleepPreview() {
    VolumeFaderTheme {
        MainFaderContent(
            status = FadeStatus.Running(
                phase = FadePhase.FADING,
                phaseTotalDurationMs = 1_800_000L,
                phaseRemainingMs = 1_104_000L,
                totalDurationMs = 1_800_000L,
                totalRemainingMs = 1_104_000L,
                fadeDurationMinutes = 30,
                currentVolumeStep = 6,
                maxVolumeStep = 25,
                targetVolumePercent = 0.61f
            ),
            currentDeviceVol = 6,
            maxVolume = 25,
            fadeMinutes = 30,
            holdMinutes = 3,
            isSleepMode = true,
            selectedCurve = FadeCurve.LOGARITHMIC,
            restoreVolumeAfterPause = true,
            isBatteryUnrestricted = false,
            showAdvancedSheet = false,
            onOpenAdvancedSheet = {},
            onDismissAdvancedSheet = {},
            onToggleSleepMode = {},
            onFadeMinutesChange = {},
            onSelectHold = {},
            onSelectCurve = {},
            onToggleRestoreVolume = {},
            onOpenBatterySettings = {},
            onStartFade = {},
            onStopFade = {}
        )
    }
}
