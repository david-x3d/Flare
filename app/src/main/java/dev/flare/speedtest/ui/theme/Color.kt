package dev.flare.speedtest.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import dev.flare.speedtest.domain.ColorTheme

/** A strong flat colour and the ink that is written on it. */
@Immutable
data class Paint(val fill: Color, val ink: Color)

/**
 * A colour scheme is three paints, one per metric. [download] is also the colour of the app itself.
 * Everything else (surfaces, outlines, dark mode) is mixed from these.
 */
@Immutable
data class Swatch(val download: Paint, val upload: Paint, val ping: Paint)

private fun swatch(fill: Long, ink: Long, upFill: Long, upInk: Long, pingFill: Long, pingInk: Long) =
    Swatch(Paint(Color(fill), Color(ink)), Paint(Color(upFill), Color(upInk)), Paint(Color(pingFill), Color(pingInk)))

/** The fixed schemes; null for [ColorTheme.WALLPAPER], which is only known at runtime. */
val ColorTheme.swatch: Swatch?
    get() = when (this) {
        ColorTheme.LIME -> swatch(0xFFCDF24B, 0xFF16301C, 0xFFC9B6FF, 0xFF25124F, 0xFFFFB3CF, 0xFF4A0A26)
        ColorTheme.OCEAN -> swatch(0xFF8FCBFF, 0xFF06264D, 0xFFFFE07A, 0xFF3B2C00, 0xFFFFB59E, 0xFF4A1404)
        ColorTheme.BERRY -> swatch(0xFFFF9CC8, 0xFF4A0630, 0xFFD6EE72, 0xFF23300A, 0xFFABD6FF, 0xFF0A2A4A)
        ColorTheme.LAVENDER -> swatch(0xFFCBB8FF, 0xFF26124F, 0xFFA6F0CF, 0xFF053826, 0xFFFFD3A0, 0xFF472600)
        ColorTheme.SUN -> swatch(0xFFFFD83D, 0xFF332700, 0xFF9ED8FF, 0xFF06294A, 0xFFFFB0C8, 0xFF4A0A26)
        ColorTheme.EMBER -> swatch(0xFFFF9466, 0xFF3D1000, 0xFFFFE0A3, 0xFF3F2A00, 0xFFD3C4FF, 0xFF25124F)
        ColorTheme.MONO -> swatch(0xFFE6E6EA, 0xFF18181B, 0xFFBDBDC6, 0xFF18181B, 0xFFFAFAFA, 0xFF18181B)
        ColorTheme.WALLPAPER -> null
    }

/** Takes the "fixed" roles of a system palette, which are the same strong tones in light and dark. */
internal fun ColorScheme.toSwatch() = Swatch(
    download = Paint(primaryFixedDim, onPrimaryFixed),
    upload = Paint(tertiaryFixedDim, onTertiaryFixed),
    ping = Paint(secondaryFixed, onSecondaryFixed),
)

internal fun Swatch.lightScheme(): ColorScheme {
    val (fill, ink) = download
    fun tint(amount: Float) = lerp(Color.White, fill, amount)
    val surface = tint(0.10f)
    val text = lerp(ink, Color.Black, 0.3f)
    return lightColorScheme(
        primary = ink, onPrimary = fill, primaryContainer = fill, onPrimaryContainer = ink, inversePrimary = fill,
        secondary = lerp(ink, fill, 0.2f), onSecondary = Color.White, secondaryContainer = tint(0.6f), onSecondaryContainer = ink,
        tertiary = upload.ink, onTertiary = upload.fill, tertiaryContainer = upload.fill, onTertiaryContainer = upload.ink,
        background = surface, onBackground = text, surface = surface, onSurface = text,
        surfaceVariant = tint(0.36f), onSurfaceVariant = lerp(text, surface, 0.25f), surfaceTint = ink,
        inverseSurface = ink, inverseOnSurface = surface,
        outline = lerp(text, surface, 0.45f), outlineVariant = lerp(text, surface, 0.8f),
        surfaceBright = surface, surfaceDim = lerp(tint(0.4f), Color.Black, 0.1f),
        surfaceContainerLowest = Color.White, surfaceContainerLow = tint(0.18f), surfaceContainer = tint(0.26f),
        surfaceContainerHigh = tint(0.32f), surfaceContainerHighest = tint(0.4f),
    )
}

internal fun Swatch.darkScheme(): ColorScheme {
    val (fill, ink) = download
    val surface = lerp(Color.Black, ink, 0.45f)
    fun raise(amount: Float) = lerp(surface, fill, amount)
    val text = lerp(Color.White, fill, 0.14f)
    return darkColorScheme(
        primary = fill, onPrimary = ink, primaryContainer = fill, onPrimaryContainer = ink, inversePrimary = ink,
        secondary = lerp(fill, Color.White, 0.3f), onSecondary = ink, secondaryContainer = raise(0.26f), onSecondaryContainer = text,
        tertiary = upload.fill, onTertiary = upload.ink, tertiaryContainer = upload.fill, onTertiaryContainer = upload.ink,
        background = surface, onBackground = text, surface = surface, onSurface = text,
        surfaceVariant = raise(0.2f), onSurfaceVariant = lerp(text, surface, 0.25f), surfaceTint = fill,
        inverseSurface = text, inverseOnSurface = ink,
        outline = lerp(text, surface, 0.45f), outlineVariant = lerp(text, surface, 0.75f),
        surfaceBright = raise(0.24f), surfaceDim = surface,
        surfaceContainerLowest = lerp(surface, Color.Black, 0.4f), surfaceContainerLow = raise(0.05f), surfaceContainer = raise(0.09f),
        surfaceContainerHigh = raise(0.13f), surfaceContainerHighest = raise(0.17f),
    )
}
