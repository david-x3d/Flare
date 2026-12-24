package dev.flare.speedtest.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/*
 * Flare's own scheme. The tones are generated with Google's material-color-utilities from the logo's
 * flame (#FF5A1F, primary), an amber (secondary) and a violet (tertiary); the containers are turned
 * up on top because they carry the big colour blocks of the app. Each metric owns one role:
 * download is primary, upload is tertiary, latency is secondary.
 */

val FlareDarkColors = darkColorScheme(
    primary = Color(0xFFFFB59E),
    onPrimary = Color(0xFF5E1700),
    primaryContainer = Color(0xFFFF6B35),
    onPrimaryContainer = Color(0xFF2E0900),
    inversePrimary = Color(0xFFAE3200),
    secondary = Color(0xFFF0BE73),
    onSecondary = Color(0xFF432C00),
    secondaryContainer = Color(0xFF614000),
    onSecondaryContainer = Color(0xFFFFDDAF),
    tertiary = Color(0xFFC7BFFF),
    onTertiary = Color(0xFF2B1291),
    tertiaryContainer = Color(0xFF9C8FFF),
    onTertiaryContainer = Color(0xFF160658),
    background = Color(0xFF1B110E),
    onBackground = Color(0xFFF3DED8),
    surface = Color(0xFF1B110E),
    onSurface = Color(0xFFF3DED8),
    surfaceVariant = Color(0xFF58423B),
    onSurfaceVariant = Color(0xFFDFC0B6),
    surfaceTint = Color(0xFFFFB59E),
    inverseSurface = Color(0xFFF3DED8),
    inverseOnSurface = Color(0xFF3A2E2A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFFA78A82),
    outlineVariant = Color(0xFF58423B),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF433633),
    surfaceDim = Color(0xFF1B110E),
    surfaceContainerLowest = Color(0xFF150C09),
    surfaceContainerLow = Color(0xFF241916),
    surfaceContainer = Color(0xFF281D1A),
    surfaceContainerHigh = Color(0xFF332724),
    surfaceContainerHighest = Color(0xFF3E322E),
)

val FlareLightColors = lightColorScheme(
    primary = Color(0xFFAE3200),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFF8F6B),
    onPrimaryContainer = Color(0xFF3A0B00),
    inversePrimary = Color(0xFFFFB59E),
    secondary = Color(0xFF7C5715),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFD08A),
    onSecondaryContainer = Color(0xFF432C00),
    tertiary = Color(0xFF5B4CC1),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFBDB4FF),
    onTertiaryContainer = Color(0xFF1A0A66),
    background = Color(0xFFFFF8F6),
    onBackground = Color(0xFF231917),
    surface = Color(0xFFFFF8F6),
    onSurface = Color(0xFF231917),
    surfaceVariant = Color(0xFFFDDBD2),
    onSurfaceVariant = Color(0xFF58423B),
    surfaceTint = Color(0xFFAE3200),
    inverseSurface = Color(0xFF392E2B),
    inverseOnSurface = Color(0xFFFFEDE8),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    outline = Color(0xFF8C7169),
    outlineVariant = Color(0xFFDFC0B6),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFF8F6),
    surfaceDim = Color(0xFFE8D6D1),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFF1ED),
    surfaceContainer = Color(0xFFFCEAE5),
    surfaceContainerHigh = Color(0xFFF7E4DF),
    surfaceContainerHighest = Color(0xFFF1DFDA),
)
