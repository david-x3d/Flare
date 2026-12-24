package dev.flare.speedtest.ui.test

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import androidx.graphics.shapes.Morph
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.SpeedTestError
import dev.flare.speedtest.ui.components.StageButton
import dev.flare.speedtest.ui.components.SystemBars
import dev.flare.speedtest.ui.components.bounceIn
import dev.flare.speedtest.ui.components.formatBytes
import dev.flare.speedtest.ui.components.label
import dev.flare.speedtest.ui.theme.BigStyle
import dev.flare.speedtest.ui.theme.Flare
import dev.flare.speedtest.ui.theme.Stage
import kotlinx.coroutines.launch

/** Text size that follows the screen instead of the font setting, for headlines that are huge anyway. */
@Composable
internal fun Dp.asText(): TextUnit = with(LocalDensity.current) { toSp() }

@Composable
private fun SpeedTestError.message(): String = when (this) {
    SpeedTestError.Offline -> stringResource(R.string.error_offline)
    is SpeedTestError.Unreachable -> stringResource(R.string.error_unreachable, host)
    SpeedTestError.Timeout -> stringResource(R.string.error_timeout)
    SpeedTestError.RateLimited -> stringResource(R.string.error_rate_limited)
    SpeedTestError.NetworkChanged -> stringResource(R.string.error_network_changed)
    is SpeedTestError.EndpointChanged -> stringResource(
        R.string.error_endpoint_changed,
        httpCode?.let { "HTTP $it" } ?: detail ?: stringResource(R.string.error_no_detail),
    )
    is SpeedTestError.Unknown -> stringResource(R.string.error_unknown, message ?: stringResource(R.string.error_no_detail))
}

/** The start screen: one question, one button. A failed test answers in the same place. */
@Composable
fun ReadyStage(state: TestUiState, onStart: () -> Unit, onHistory: () -> Unit, onSettings: () -> Unit, modifier: Modifier = Modifier) {
    val palette = Flare.palette
    val error = state.error
    val stage = palette.stage(if (error == null) palette.download else palette.ping)
    SystemBars(stage.back, stage.back)

    // The blossom hangs on a spring: drag it anywhere, let go and it swings back.
    val scope = rememberCoroutineScope()
    val pull = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val release = spring<Offset>(dampingRatio = 0.35f, stiffness = 180f)
    val drag = Modifier.pointerInput(Unit) {
        detectDragGestures(
            onDragEnd = { scope.launch { pull.animateTo(Offset.Zero, release) } },
            onDragCancel = { scope.launch { pull.animateTo(Offset.Zero, release) } },
        ) { change, amount ->
            change.consume()
            scope.launch { pull.snapTo(pull.value + amount * 0.6f) }
        }
    }
    BoxWithConstraints(modifier.fillMaxSize().background(stage.back).then(drag)) {
        val wide = maxWidth > maxHeight
        val screenWidth = maxWidth
        val shortest = minOf(maxWidth, maxHeight)
        val title = (if (wide) maxHeight * 0.13f else minOf(maxWidth * 0.135f, maxHeight * 0.075f)).coerceIn(34.dp, 88.dp)
        val height = if (shortest < 480.dp && wide) ButtonDefaults.MediumContainerHeight else ButtonDefaults.LargeContainerHeight
        val density = LocalDensity.current
        var textHeight by remember { mutableStateOf(0.dp) }
        // Where the words begin; the dark flower must stay above them.
        val textTop = maxHeight - WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding() - height - 40.dp - textHeight
        val button = lerp(stage.back, stage.front, 0.24f)
        Blossom(stage, if (wide) null else textTop, { pull.value }, Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLargeEmphasized, color = stage.front, modifier = Modifier.weight(1f))
                StageButton(Icons.Rounded.History, stringResource(R.string.nav_history), button, stage.front, onClick = onHistory)
                StageButton(Icons.Rounded.Tune, stringResource(R.string.nav_settings), button, stage.front, onClick = onSettings)
            }
            // Sits at the bottom; scrolls when a long error or a large font needs more room.
            BoxWithConstraints(Modifier.weight(1f)) {
                val scroll = rememberScrollState()
                Column(
                    Modifier.verticalScroll(scroll, enabled = scroll.maxValue > 0).heightIn(min = maxHeight).padding(horizontal = 4.dp).bounceIn(1),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Column(Modifier.onSizeChanged { textHeight = with(density) { it.height.toDp() } }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(if (error == null) R.string.ready_title else R.string.error_title),
                        style = BigStyle.copy(fontSize = title.asText(), lineHeight = (title * 1.02f).asText()),
                        color = stage.front,
                        modifier = Modifier.widthIn(max = if (wide) screenWidth * 0.62f else 9 * title).semantics { heading() },
                    )
                    Text(
                        error?.message() ?: stringResource(R.string.ready_hint, state.networkType.label(), state.plan.maxSeconds, formatBytes(state.plan.maxBytes)),
                        style = MaterialTheme.typography.titleMedium,
                        color = stage.front,
                        modifier = Modifier.widthIn(max = 520.dp),
                    )
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
            val description = stringResource(R.string.cd_start)
            Button(
                onClick = onStart,
                shapes = ButtonDefaults.shapesFor(height),
                colors = ButtonDefaults.buttonColors(stage.front, stage.back),
                modifier = Modifier.padding(vertical = 12.dp).widthIn(max = 480.dp).fillMaxWidth().height(height).bounceIn(2).semantics { contentDescription = description },
            ) {
                Text(
                    stringResource(if (error == null) R.string.test_start else R.string.action_retry),
                    style = BigStyle.copy(fontSize = (if (error == null) 30.dp else 24.dp).asText()),
                    maxLines = 1,
                )
            }
        }
    }
}

/** Two slowly turning Material shapes that breathe, kept above [floor] or, without one, on the right. */
@Composable
private fun Blossom(stage: Stage, floor: Dp?, pull: () -> Offset, modifier: Modifier) {
    val grow = remember { Animatable(0.5f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 160f)) }
    val transition = rememberInfiniteTransition(label = "blossom")
    val turn = transition.animateFloat(0f, 360f, infiniteRepeatable(tween(60_000, easing = LinearEasing)), label = "turn")
    val breathe = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(4_000), RepeatMode.Reverse), label = "breathe")
    val outer = remember { Morph(MaterialShapes.Cookie7Sided, MaterialShapes.SoftBurst) }
    val inner = remember { Morph(MaterialShapes.Cookie9Sided, MaterialShapes.Flower) }
    val outerPath = remember { Path() }
    val innerPath = remember { Path() }
    Box(
        modifier.drawBehind {
            val room = floor?.toPx() ?: size.height
            val reach = if (floor == null) size.height * 1.15f else minOf(size.width * 1.2f, size.height * 0.56f, (room - 56.dp.toPx()) / 0.62f).coerceAtLeast(1f)
            val center = if (floor == null) Offset(size.width - reach * 0.36f, size.height * 0.46f) else Offset(size.width * 0.7f, minOf(size.height * 0.33f, room - reach * 0.32f))
            drawMorph(outer, breathe.value, -turn.value, stage.shade, center + pull() * 0.5f, reach * grow.value, outerPath)
            drawMorph(inner, breathe.value, turn.value, stage.front, center + pull(), reach * 0.6f * (grow.value * 1.6f - 0.6f), innerPath)
        },
    )
}

/** Draws a normalized (0..1) morph around [center]. */
private fun DrawScope.drawMorph(morph: Morph, progress: Float, degrees: Float, color: Color, center: Offset, diameter: Float, path: Path) {
    morph.toPath(progress, path)
    withTransform({
        rotate(degrees, center)
        scale(diameter, diameter, center)
        translate(center.x - 0.5f, center.y - 0.5f)
    }) { drawPath(path, color) }
}
