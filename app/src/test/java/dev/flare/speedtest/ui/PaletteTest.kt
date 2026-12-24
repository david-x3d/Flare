package dev.flare.speedtest.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import dev.flare.speedtest.domain.ColorTheme
import dev.flare.speedtest.ui.theme.FlarePalette
import dev.flare.speedtest.ui.theme.darkScheme
import dev.flare.speedtest.ui.theme.lightScheme
import dev.flare.speedtest.ui.theme.swatch
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteTest {
    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    /** WCAG AA for text is 4.5, for icons 3. */
    @Test
    fun `every colour scheme stays readable in light and dark`() {
        ColorTheme.entries.mapNotNull { theme -> theme.swatch?.let { theme to it } }.forEach { (theme, swatch) ->
            fun check(name: String, a: Color, b: Color, min: Float = 4.5f) =
                assertTrue("$theme $name ${contrast(a, b)}", contrast(a, b) >= min)
            listOf(false, true).forEach { dark ->
                val c = if (dark) swatch.darkScheme() else swatch.lightScheme()
                val mode = if (dark) "dark" else "light"
                check("$mode text", c.onSurface, c.surface)
                check("$mode text on card", c.onSurface, c.surfaceContainerHighest)
                check("$mode secondary text", c.onSurfaceVariant, c.surfaceContainer)
                check("$mode primary", c.onPrimary, c.primary)
                check("$mode chip", c.onSecondaryContainer, c.secondaryContainer)
                check("$mode switch", c.primary, c.surfaceContainer, 3f)
                val palette = FlarePalette(swatch, dark)
                listOf(palette.download, palette.upload, palette.ping).forEach {
                    val stage = palette.stage(it)
                    check("$mode stage", stage.front, stage.back, 7f)
                    check("$mode shade", stage.front, stage.shade)
                }
            }
        }
    }
}
