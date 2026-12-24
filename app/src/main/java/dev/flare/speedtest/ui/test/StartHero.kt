package dev.flare.speedtest.ui.test

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import dev.flare.speedtest.R
import dev.flare.speedtest.ui.theme.Flare

/** The one big button: a slowly turning Material shape that breathes between two forms. */
@Composable
fun StartHero(onStart: () -> Unit, size: Dp, modifier: Modifier = Modifier) {
    val front = Flare.palette.download
    val back = Flare.palette.latency.container
    val motion = MaterialTheme.motionScheme
    val transition = rememberInfiniteTransition(label = "hero")
    val turn = transition.animateFloat(0f, 360f, infiniteRepeatable(tween(40_000, easing = LinearEasing)), label = "turn")
    val breathe = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(3_200), RepeatMode.Reverse), label = "breathe")
    val frontMorph = remember { Morph(MaterialShapes.Cookie12Sided, MaterialShapes.Cookie9Sided) }
    val backMorph = remember { Morph(MaterialShapes.Cookie9Sided, MaterialShapes.Sunny) }
    val frontPath = remember { Path() }
    val backPath = remember { Path() }

    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press = animateFloatAsState(if (pressed) 0.9f else 1f, motion.fastSpatialSpec(), label = "press")

    Box(
        modifier
            .size(size)
            .graphicsLayer {
                scaleX = press.value
                scaleY = press.value
            }
            .drawBehind {
                drawMorph(backMorph, breathe.value, -turn.value, back.copy(alpha = 0.55f), scale = 1f, backPath)
                drawMorph(frontMorph, breathe.value, turn.value, front.container, scale = 0.84f, frontPath)
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(size * 0.84f)
                .clip(CircleShape)
                .clickable(source, indication = null, role = Role.Button, onClickLabel = stringResource(R.string.cd_start), onClick = onStart),
            contentAlignment = Alignment.Center,
        ) {
            Column(Modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = front.onContainer, modifier = Modifier.size(size * 0.2f))
                Text(stringResource(R.string.test_start), style = MaterialTheme.typography.displayMediumEmphasized, color = front.onContainer)
            }
        }
    }
}

/** Draws a normalized (0..1) morph centred in the available space. */
private fun DrawScope.drawMorph(morph: Morph, progress: Float, degrees: Float, color: Color, scale: Float, path: Path) {
    morph.toPath(progress, path)
    withTransform({
        rotate(degrees, center)
        scale(size.width * scale, size.height * scale, center)
        translate(center.x - 0.5f, center.y - 0.5f)
    }) { drawPath(path, color) }
}
