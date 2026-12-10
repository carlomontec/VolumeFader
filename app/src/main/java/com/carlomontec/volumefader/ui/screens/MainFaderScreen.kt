package com.carlomontec.volumefader.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlomontec.volumefader.audio.AudioVolumeManager
import com.carlomontec.volumefader.audio.FadeCurve
import com.carlomontec.volumefader.model.FadeStatus
import com.carlomontec.volumefader.service.VolumeFadeService
import com.carlomontec.volumefader.ui.theme.AccentRed
import com.carlomontec.volumefader.ui.theme.AccentTeal
import com.carlomontec.volumefader.ui.theme.CardDark
import com.carlomontec.volumefader.ui.theme.DeepBlack
import com.carlomontec.volumefader.ui.theme.SurfaceDark
import com.carlomontec.volumefader.ui.theme.TextPrimary
import com.carlomontec.volumefader.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun MainFaderScreen(
    onStartFade: (durationMinutes: Int, curve: FadeCurve, pauseOnFinish: Boolean) -> Unit,
    onStopFade: () -> Unit
) {
    val context = LocalContext.current
    val audioVolumeManager = remember { AudioVolumeManager(context) }
    val status by VolumeFadeService.statusFlow.collectAsState()

    var inputMinutesText by remember { mutableStateOf("30") }
    val currentDeviceVol by remember(audioVolumeManager) {
        audioVolumeManager.observeMusicVolume()
    }.collectAsState(initial = audioVolumeManager.currentVolume)

    val isRunning = status is FadeStatus.Running
    val runningStatus = status as? FadeStatus.Running

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepBlack)
            .systemBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // App Title
        Text(
            text = "VolumeFader POC",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            modifier = Modifier.padding(top = 16.dp)
        )
        Text(
            text = "Linear sleep timer proof of concept",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )

        // Device Volume & POC Immediate Hardware Check Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceDark)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Hardware Stream Verification",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                val displayedVol = if (isRunning && runningStatus != null) {
                    runningStatus.currentVolumeStep
                } else {
                    currentDeviceVol
                }
                Text(
                    text = "Current Volume: $displayedVol / ${audioVolumeManager.maxVolume}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = AccentTeal
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            audioVolumeManager.testStepDown()
                        },
                        modifier = Modifier.weight(1f),
                        enabled = !isRunning
                    ) {
                        Icon(Icons.Default.VolumeDown, contentDescription = null, tint = AccentTeal)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test Vol -", color = TextPrimary)
                    }
                    OutlinedButton(
                        onClick = {
                            audioVolumeManager.testStepUp()
                        },
                        modifier = Modifier.weight(1f),
                        enabled = !isRunning
                    ) {
                        Icon(Icons.Default.VolumeUp, contentDescription = null, tint = AccentTeal)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test Vol +", color = TextPrimary)
                    }
                }
            }
        }

        // Live Counter Card (Shows either the countdown or the input field)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceDark)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isRunning && runningStatus != null) {
                    val remainingSeconds = (runningStatus.remainingMs / 1000).coerceAtLeast(0)
                    val mins = remainingSeconds / 60
                    val secs = remainingSeconds % 60

                    Text(
                        text = "Time Remaining",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = String.format(Locale.US, "%02d:%02d", mins, secs),
                        fontSize = 64.sp,
                        fontWeight = FontWeight.Light,
                        fontFamily = FontFamily.Monospace,
                        color = AccentTeal
                    )
                } else {
                    Text(
                        text = "Set Fade Duration",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = inputMinutesText,
                        onValueChange = { inputMinutesText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Minutes") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = AccentTeal,
                            unfocusedBorderColor = CardDark,
                            focusedLabelColor = AccentTeal,
                            unfocusedLabelColor = TextSecondary
                        ),
                        modifier = Modifier.fillMaxWidth(0.7f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Start / Stop Action Button
        if (isRunning) {
            Button(
                onClick = onStopFade,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentRed)
            ) {
                Icon(Icons.Default.Stop, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Stop",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            val parsedMinutes = inputMinutesText.toIntOrNull() ?: 0
            val isInputValid = parsedMinutes > 0

            Button(
                onClick = {
                    onStartFade(parsedMinutes, FadeCurve.LINEAR, true)
                },
                enabled = isInputValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentTeal)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = DeepBlack)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Start",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = DeepBlack
                )
            }
        }
    }
}
