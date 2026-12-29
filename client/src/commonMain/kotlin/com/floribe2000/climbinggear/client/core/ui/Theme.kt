package com.floribe2000.climbinggear.client.core.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val lightColors =
    lightColorScheme(
        primary = Color(0xFF1F5F5B),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFBCEBE5),
        onPrimaryContainer = Color(0xFF00201E),
        secondary = Color(0xFF4A6361),
        secondaryContainer = Color(0xFFCCE8E5),
        onSecondaryContainer = Color(0xFF051F1E),
        tertiary = Color(0xFF9A4521),
        tertiaryContainer = Color(0xFFFFDBCF),
        onTertiaryContainer = Color(0xFF380D00),
        background = Color(0xFFF7FAF9),
        surface = Color(0xFFF7FAF9),
        onSurface = Color(0xFF171D1C),
        surfaceVariant = Color(0xFFDAE5E3),
        onSurfaceVariant = Color(0xFF3F4948),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF0F5F3),
        surfaceContainer = Color(0xFFEBEFEE),
        surfaceContainerHigh = Color(0xFFE5E9E8),
        surfaceContainerHighest = Color(0xFFDFE4E3),
        outline = Color(0xFF6F7978),
        outlineVariant = Color(0xFFBEC9C7),
    )

private val darkColors =
    darkColorScheme(
        primary = Color(0xFFA0CFC9),
        onPrimary = Color(0xFF003734),
        primaryContainer = Color(0xFF004F4B),
        onPrimaryContainer = Color(0xFFBCEBE5),
        secondary = Color(0xFFB1CCC9),
        secondaryContainer = Color(0xFF334B49),
        onSecondaryContainer = Color(0xFFCCE8E5),
        tertiary = Color(0xFFFFB599),
        tertiaryContainer = Color(0xFF7B2E0C),
        onTertiaryContainer = Color(0xFFFFDBCF),
        background = Color(0xFF101414),
        surface = Color(0xFF101414),
        onSurface = Color(0xFFDFE4E3),
        surfaceVariant = Color(0xFF3F4948),
        onSurfaceVariant = Color(0xFFBEC9C7),
        surfaceContainerLowest = Color(0xFF0B0F0F),
        surfaceContainerLow = Color(0xFF171D1C),
        surfaceContainer = Color(0xFF1B2120),
        surfaceContainerHigh = Color(0xFF262B2B),
        surfaceContainerHighest = Color(0xFF303636),
        outline = Color(0xFF899392),
        outlineVariant = Color(0xFF3F4948),
    )

/** Background and text of a label that tells how urgent something is. */
@Immutable
data class SignalColor(
    val container: Color,
    val content: Color,
)

@Immutable
data class SignalColors(
    val fine: SignalColor,
    val soon: SignalColor,
    val urgent: SignalColor,
    val neutral: SignalColor,
)

private val lightSignals =
    SignalColors(
        fine = SignalColor(Color(0xFFCDEBD0), Color(0xFF0B3D17)),
        soon = SignalColor(Color(0xFFFFE2A8), Color(0xFF4A3000)),
        urgent = SignalColor(Color(0xFFFFD9D4), Color(0xFF7A0A0A)),
        neutral = SignalColor(Color(0xFFDFE4E3), Color(0xFF3A4544)),
    )

private val darkSignals =
    SignalColors(
        fine = SignalColor(Color(0xFF1E4D2B), Color(0xFFCDEBD0)),
        soon = SignalColor(Color(0xFF5C4200), Color(0xFFFFE2A8)),
        urgent = SignalColor(Color(0xFF7A1A16), Color(0xFFFFDAD6)),
        neutral = SignalColor(Color(0xFF3A4544), Color(0xFFDFE4E3)),
    )

private val LocalSignalColors = staticCompositionLocalOf { lightSignals }

val MaterialTheme.signalColors: SignalColors
    @Composable get() = LocalSignalColors.current

@Composable
fun GearTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalSignalColors provides if (dark) darkSignals else lightSignals) {
        MaterialTheme(colorScheme = if (dark) darkColors else lightColors, content = content)
    }
}
