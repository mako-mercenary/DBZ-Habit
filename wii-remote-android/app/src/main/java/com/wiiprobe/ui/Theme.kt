package com.wiiprobe.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val Scheme = darkColorScheme(
    primary = androidx.compose.ui.graphics.Color(0xFF7FD1FF),
    onPrimary = androidx.compose.ui.graphics.Color(0xFF00344A),
    secondary = androidx.compose.ui.graphics.Color(0xFFB7C7D8),
    background = androidx.compose.ui.graphics.Color(0xFF101014),
    onBackground = androidx.compose.ui.graphics.Color(0xFFE6E9EE),
    surface = androidx.compose.ui.graphics.Color(0xFF181920),
    onSurface = androidx.compose.ui.graphics.Color(0xFFE6E9EE),
    surfaceVariant = androidx.compose.ui.graphics.Color(0xFF23252E),
    onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFFBFC6D2),
    error = androidx.compose.ui.graphics.Color(0xFFFF8A80),
)

@Composable
fun ProbeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}

/** The colours the log and the findings use. */
object StatusColors {
    val good = androidx.compose.ui.graphics.Color(0xFF8BE78B)
    val warn = androidx.compose.ui.graphics.Color(0xFFFFD27F)
    val fail = androidx.compose.ui.graphics.Color(0xFFFF8A80)
    val trace = androidx.compose.ui.graphics.Color(0xFF8C93A0)
    val info = androidx.compose.ui.graphics.Color(0xFFD6DBE3)
    val pressed = androidx.compose.ui.graphics.Color(0xFF7FD1FF)
}
