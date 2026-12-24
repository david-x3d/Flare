package dev.flare.speedtest.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Surface
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import dev.flare.speedtest.domain.ThemeMode

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

val dynamicColorSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** The three colours one metric uses everywhere: for lines and icons, for filled blocks, and on top of those. */
@Immutable
data class MetricColors(val accent: Color, val container: Color, val onContainer: Color)

/** Colours with a meaning beyond Material roles: one set per metric plus a traffic light. */
@Immutable
data class FlarePalette(
    val download: MetricColors,
    val upload: MetricColors,
    val latency: MetricColors,
    val good: Color,
    val warn: Color,
    val bad: Color,
)

private val LocalFlarePalette = staticCompositionLocalOf<FlarePalette> { error("FlareTheme is missing") }

object Flare {
    val palette: FlarePalette
        @Composable @ReadOnlyComposable get() = LocalFlarePalette.current
}

private fun ColorScheme.flarePalette(dark: Boolean) = FlarePalette(
    download = MetricColors(primary, primaryContainer, onPrimaryContainer),
    upload = MetricColors(tertiary, tertiaryContainer, onTertiaryContainer),
    latency = MetricColors(secondary, secondaryContainer, onSecondaryContainer),
    good = if (dark) Color(0xFF7BDB9B) else Color(0xFF0B6B3A),
    warn = if (dark) Color(0xFFFFC145) else Color(0xFF8A5300),
    bad = error,
)

@Composable
fun FlareTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = themeMode.isDark()
    val colorScheme: ColorScheme = when {
        dynamicColor && dynamicColorSupported -> {
            val context = LocalContext.current
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        dark -> FlareDarkColors
        else -> FlareLightColors
    }
    CompositionLocalProvider(LocalFlarePalette provides remember(colorScheme, dark) { colorScheme.flarePalette(dark) }) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = remember { flareTypography() },
        ) {
            // Supplies the default content color; bare Text would otherwise render black.
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface, content = content)
        }
    }
}
