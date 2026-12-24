package dev.flare.speedtest.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import dev.flare.speedtest.R

@OptIn(ExperimentalTextApi::class)
private fun flexFamily(width: Float) = FontFamily(
    listOf(400, 500, 600, 700, 800, 900).map { weight ->
        Font(
            R.font.google_sans_flex,
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width)),
        )
    },
)

/** Google Sans Flex with its rounded terminals; one variable file covers every weight. */
val FlexFamily = flexFamily(width = 100f)

/** The same font drawn wider, for the numbers that matter. */
private val WideFamily = flexFamily(width = 112f)

/** Headlines that own the screen. Sized in dp by their callers: at this size a bigger system font no longer helps. */
val BigStyle = TextStyle(fontFamily = WideFamily, fontWeight = FontWeight.Black)

/** Big readings. Tabular figures keep live numbers from jittering sideways while they change. */
val NumberStyle = TextStyle(fontFamily = WideFamily, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum")

internal fun flareTypography(): Typography {
    val base = Typography()
    fun TextStyle.flex(weight: FontWeight? = null) = copy(fontFamily = FlexFamily, fontWeight = weight ?: fontWeight)
    return base.copy(
        displayLarge = base.displayLarge.flex(FontWeight.ExtraBold),
        displayMedium = base.displayMedium.flex(FontWeight.ExtraBold),
        displaySmall = base.displaySmall.flex(FontWeight.ExtraBold),
        headlineLarge = base.headlineLarge.flex(FontWeight.ExtraBold),
        headlineMedium = base.headlineMedium.flex(FontWeight.ExtraBold),
        headlineSmall = base.headlineSmall.flex(FontWeight.Bold),
        titleLarge = base.titleLarge.flex(FontWeight.Bold),
        titleMedium = base.titleMedium.flex(FontWeight.Bold),
        titleSmall = base.titleSmall.flex(FontWeight.Bold),
        bodyLarge = base.bodyLarge.flex(),
        bodyMedium = base.bodyMedium.flex(),
        bodySmall = base.bodySmall.flex(),
        labelLarge = base.labelLarge.flex(FontWeight.SemiBold),
        labelMedium = base.labelMedium.flex(FontWeight.SemiBold),
        labelSmall = base.labelSmall.flex(FontWeight.SemiBold),
        displayLargeEmphasized = base.displayLargeEmphasized.flex(FontWeight.Black),
        displayMediumEmphasized = base.displayMediumEmphasized.flex(FontWeight.Black),
        displaySmallEmphasized = base.displaySmallEmphasized.flex(FontWeight.Black),
        headlineLargeEmphasized = base.headlineLargeEmphasized.flex(FontWeight.Black),
        headlineMediumEmphasized = base.headlineMediumEmphasized.flex(FontWeight.Black),
        headlineSmallEmphasized = base.headlineSmallEmphasized.flex(FontWeight.ExtraBold),
        titleLargeEmphasized = base.titleLargeEmphasized.flex(FontWeight.ExtraBold),
        titleMediumEmphasized = base.titleMediumEmphasized.flex(FontWeight.ExtraBold),
        titleSmallEmphasized = base.titleSmallEmphasized.flex(FontWeight.ExtraBold),
        bodyLargeEmphasized = base.bodyLargeEmphasized.flex(),
        bodyMediumEmphasized = base.bodyMediumEmphasized.flex(),
        bodySmallEmphasized = base.bodySmallEmphasized.flex(),
        labelLargeEmphasized = base.labelLargeEmphasized.flex(FontWeight.Bold),
        labelMediumEmphasized = base.labelMediumEmphasized.flex(FontWeight.Bold),
        labelSmallEmphasized = base.labelSmallEmphasized.flex(FontWeight.Bold),
    )
}
