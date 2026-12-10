package com.carlomontec.volumefader.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = OledTextPrimary,
    onPrimary = OledBlack,
    surface = OledBlack,
    onSurface = OledTextPrimary,
    background = OledBlack,
    onBackground = OledTextPrimary,
    error = OledRingFade
)

@Composable
fun VolumeFaderTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content
    )
}
