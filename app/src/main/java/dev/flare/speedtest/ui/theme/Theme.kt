package dev.flare.speedtest.ui.theme

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Surface
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import dev.flare.speedtest.domain.ColorTheme
import dev.flare.speedtest.domain.ThemeMode

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

val wallpaperColorsSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** Two colours that fill a whole screen: what lies behind and what is drawn on it. */
@Immutable
data class Stage(val back: Color, val front: Color) {
    /** A step from [back] towards [front], for shapes that should stay in the background. */
    val shade: Color get() = lerp(back, front, 0.12f)
}

/** The colours of the full-screen parts of the app; ordinary pages use the Material scheme. */
@Immutable
data class FlarePalette(val swatch: Swatch, val dark: Boolean) {
    val download get() = swatch.download
    val upload get() = swatch.upload
    val ping get() = swatch.ping

    /** Light mode writes ink on colour, dark mode lets the colour glow on its own darkened ink. */
    fun stage(paint: Paint): Stage =
        if (dark) Stage(lerp(paint.ink, Color.Black, 0.35f), paint.fill) else Stage(paint.fill, paint.ink)

    /** A readable tone of [paint] for small icons on ordinary surfaces. */
    fun accent(paint: Paint): Color = if (dark) paint.fill else paint.ink
}

private val LocalFlarePalette = staticCompositionLocalOf<FlarePalette> { error("FlareTheme is missing") }

object Flare {
    val palette: FlarePalette
        @Composable @ReadOnlyComposable get() = LocalFlarePalette.current
}

@RequiresApi(Build.VERSION_CODES.S)
@Composable
private fun wallpaperSwatch(): Swatch {
    val context = LocalContext.current
    return remember(context, LocalConfiguration.current) { dynamicLightColorScheme(context).toSwatch() }
}

/** The expressive motion scheme with softer springs, so everything that moves visibly bounces. */
private object BouncyMotion : MotionScheme by MotionScheme.expressive() {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.55f, stiffness = 380f)
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.45f, stiffness = 700f)
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.6f, stiffness = 200f)
}

/** The colours of a scheme on this device; wallpaper colours fall back to the default before Android 12. */
@Composable
fun ColorTheme.resolve(): Swatch = swatch
    ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) wallpaperSwatch() else checkNotNull(ColorTheme.LIME.swatch)

@Composable
fun FlareTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    colorTheme: ColorTheme = ColorTheme.LIME,
    content: @Composable () -> Unit,
) {
    val dark = themeMode.isDark()
    val swatch = colorTheme.resolve()
    val palette = remember(swatch, dark) { FlarePalette(swatch, dark) }
    CompositionLocalProvider(LocalFlarePalette provides palette) {
        MaterialExpressiveTheme(
            colorScheme = remember(palette) { if (dark) swatch.darkScheme() else swatch.lightScheme() },
            motionScheme = BouncyMotion,
            typography = remember { flareTypography() },
        ) {
            // Supplies the default content color; bare Text would otherwise render black.
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface, content = content)
        }
    }
}
