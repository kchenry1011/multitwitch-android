package com.multitwitch.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val TwitchPurple = Color(0xFF9146FF)
val TwitchPurpleLight = Color(0xFFBF94FF)
val TwitchBg = Color(0xFF0E0E10)
val TwitchSurface = Color(0xFF18181B)
val TwitchSurfaceHigh = Color(0xFF26262C)
val TwitchTextPrimary = Color(0xFFEFEFF1)
val TwitchTextSecondary = Color(0xFFADADB8)
val TwitchLiveRed = Color(0xFFEB0400)
val YouTubeRed = Color(0xFFFF0033)
val TwitchBorder = Color(0xFF323239)

private val MultiTwitchColorScheme = darkColorScheme(
    primary = TwitchPurple,
    onPrimary = Color.White,
    secondary = TwitchPurpleLight,
    onSecondary = Color(0xFF18181B),
    background = TwitchBg,
    onBackground = TwitchTextPrimary,
    surface = TwitchSurface,
    onSurface = TwitchTextPrimary,
    surfaceVariant = TwitchSurfaceHigh,
    onSurfaceVariant = TwitchTextSecondary,
    outline = TwitchBorder,
    error = TwitchLiveRed,
    onError = Color.White
)

@Composable
fun MultiTwitchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MultiTwitchColorScheme,
        content = content
    )
}
