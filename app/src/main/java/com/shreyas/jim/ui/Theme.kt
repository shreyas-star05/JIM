package com.shreyas.jim.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** JIM's palette: near-black with a volt-green accent, plus one colour per kind of watch data. */
object Jim {
    val bg = Color(0xFF0F1115)
    val surface = Color(0xFF171A21)
    val card = Color(0xFF1C2029)
    val cardHigh = Color(0xFF242934)
    val line = Color(0xFF2C313C)
    val text = Color(0xFFF2F4F8)
    val dim = Color(0xFFA3AAB8)
    val faint = Color(0xFF6B7280)

    val volt = Color(0xFFD4FF3A)
    val onVolt = Color(0xFF12140A)
    val heart = Color(0xFFFF4D6D)
    val sleep = Color(0xFF8B7CFF)
    val steps = Color(0xFF3DD6C8)
    val body = Color(0xFFFFB547)
    val fire = Color(0xFFFF8A3D)
    val oxygen = Color(0xFF4DA3FF)
    val gold = Color(0xFFFFD25A)

    /** Heart-rate zones 1..5. */
    val zones = listOf(Color(0xFF7C8796), Color(0xFF3DD6C8), Color(0xFF8BE04E), Color(0xFFFFB547), Color(0xFFFF4D6D))
}

private val scheme = darkColorScheme(
    primary = Jim.volt,
    onPrimary = Jim.onVolt,
    primaryContainer = Color(0xFF3A4512),
    onPrimaryContainer = Jim.volt,
    secondary = Jim.steps,
    onSecondary = Color(0xFF00201D),
    secondaryContainer = Jim.cardHigh,
    onSecondaryContainer = Jim.text,
    tertiary = Jim.heart,
    background = Jim.bg,
    onBackground = Jim.text,
    surface = Jim.surface,
    onSurface = Jim.text,
    surfaceVariant = Jim.card,
    onSurfaceVariant = Jim.dim,
    surfaceContainer = Jim.surface,
    surfaceContainerHigh = Jim.cardHigh,
    surfaceContainerHighest = Jim.cardHigh,
    surfaceContainerLow = Jim.surface,
    surfaceContainerLowest = Jim.bg,
    outline = Jim.line,
    outlineVariant = Jim.line,
    error = Color(0xFFFF6B6B),
)

private val base = Typography()

private val typography = base.copy(
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
)

val NumberStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = 17.sp)

@Composable
fun JimTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
