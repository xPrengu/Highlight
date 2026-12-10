package com.highlight.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Lime = Color(0xFFB7F36B)
private val Ink = Color(0xFF10110F)
private val Forest = Color(0xFF171A16)
private val CardInk = Color(0xFF20241F)
private val Paper = Color(0xFFF4F5EF)
private val SoftWhite = Color(0xFFE9EBE2)
private val Muted = Color(0xFF9DA598)
private val Violet = Color(0xFFB5A2FF)

@Composable
fun HighlightTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) {
        darkColorScheme(
            primary = Lime,
            onPrimary = Ink,
            secondary = Violet,
            onSecondary = Ink,
            background = Ink,
            onBackground = SoftWhite,
            surface = Forest,
            onSurface = SoftWhite,
            surfaceVariant = CardInk,
            onSurfaceVariant = Muted,
            outline = Color(0xFF434A40),
            error = Color(0xFFFF8F83)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF426B17),
            onPrimary = Color.White,
            secondary = Color(0xFF6650A4),
            background = Paper,
            surface = Color.White,
            surfaceVariant = Color(0xFFE8EDE1),
            onSurfaceVariant = Color(0xFF596354),
            error = Color(0xFFBA1A1A)
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

