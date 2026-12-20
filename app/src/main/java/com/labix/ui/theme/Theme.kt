package com.labix.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    density: DsDensity = DsDensity.COMPACT,
    inputMode: DsInputMode = DsInputMode.COARSE,
    highContrast: Boolean = false,
    content: @Composable () -> Unit,
) {
    DsTheme(
        darkTheme = darkTheme,
        density = density,
        inputMode = inputMode,
        highContrast = highContrast,
        content = content
    )
}
