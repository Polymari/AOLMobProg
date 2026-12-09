package com.bandingjalan.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/**
 * E3 "Travel Journal" theme (FullApp spec §9). Light scheme only in FA-1 and
 * dynamic color is OFF (D-FA1): the brand scheme always applies. The
 * [darkTheme]/[dynamicColor] parameters are kept for call compatibility.
 */
@Composable
fun BandingJalanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = E3ColorScheme,
        typography = E3Typography,
        shapes = E3Shapes,
        content = content,
    )
}
