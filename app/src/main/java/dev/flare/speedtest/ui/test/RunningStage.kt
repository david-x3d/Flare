package dev.flare.speedtest.ui.test

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.LaunchedEffect
import kotlin.math.abs
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import dev.flare.speedtest.ui.theme.FlarePalette
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.TestPhase
import dev.flare.speedtest.ui.components.SystemBars
import dev.flare.speedtest.ui.components.formatMillis
import dev.flare.speedtest.ui.components.formatSpeed
import dev.flare.speedtest.ui.components.label
import dev.flare.speedtest.ui.theme.BigStyle
import dev.flare.speedtest.ui.theme.Flare
import dev.flare.speedtest.ui.theme.NumberStyle
import dev.flare.speedtest.ui.theme.Paint
import kotlin.math.PI
import kotlin.math.sin

internal fun FlarePalette.of(phase: TestPhase): Paint = when (phase) {
    TestPhase.PING -> ping
    TestPhase.UPLOAD -> upload
    else -> download
}

/**
 * The whole screen is the gauge: the faster the link, the higher the tide. Everything written on it
 * is drawn twice, in ink above the water line and in the backdrop colour below it.
 */
@Composable
fun RunningStage(state: TestUiState, onStop: () -> Unit, modifier: Modifier = Modifier) {
    val motion = MaterialTheme.motionScheme
    val palette = Flare.palette
    val target = palette.stage(palette.of(state.phase))
    val back by animateColorAsState(target.back, motion.slowEffectsSpec(), label = "back")
    val front by animateColorAsState(target.front, motion.slowEffectsSpec(), label = "front")
    val shade by animateColorAsState(target.shade, motion.slowEffectsSpec(), label = "shade")

    // The water has mass: it overshoots, and the faster it moves the higher the waves.
    val level = remember { Animatable(0f) }
    val goal = if (state.phase == TestPhase.PING) 0.12f else 0.12f + 0.74f * GaugeScale.fraction(state.liveMbps)
    LaunchedEffect(goal) { level.animateTo(goal, spring(dampingRatio = 0.45f, stiffness = 45f)) }
    fun swellOf(calm: Float) = calm * (1f + (abs(level.velocity) * 2.5f).coerceAtMost(1.6f))
    val flow = rememberInfiniteTransition(label = "tide")
        .animateFloat(0f, 2f * PI.toFloat(), infiniteRepeatable(tween(2_600, easing = LinearEasing)), label = "flow")
    val water = remember { Path() }
    val swell = remember { Path() }
    SystemBars(back, front)

    Box(
        modifier
            .fillMaxSize()
            .background(back)
            .drawBehind {
                tide(swell, size, level.value + 0.025f, swellOf(12.dp.toPx()), flow.value + 1.9f)
                tide(water, size, level.value, swellOf(12.dp.toPx()), flow.value)
                drawPath(swell, shade)
                drawPath(water, front)
            },
    ) {
        RunningContent(state, ink = front, paper = back, onStop = onStop)
        RunningContent(
            state, ink = back, paper = front, onStop = null,
            Modifier.clearAndSetSemantics {}.drawWithContent {
                tide(water, size, level.value, swellOf(12.dp.toPx()), flow.value)
                clipPath(water) { this@drawWithContent.drawContent() }
            },
        )
    }
}

/** Fills [path] with everything below a wave at [level] (0 = bottom, 1 = top). */
private fun tide(path: Path, size: Size, level: Float, amplitude: Float, phase: Float) {
    path.rewind()
    val y = size.height * (1f - level)
    val steps = 48
    path.moveTo(0f, size.height)
    for (i in 0..steps) {
        val x = size.width * i / steps
        path.lineTo(x, y + amplitude * sin(3f * PI.toFloat() * i / steps + phase))
    }
    path.lineTo(size.width, size.height)
    path.close()
}

/** One of the two colour layers; only the one with [onStop] can be touched. */
@Composable
private fun RunningContent(state: TestUiState, ink: Color, paper: Color, onStop: (() -> Unit)?, modifier: Modifier = Modifier) {
    val ping = state.phase == TestPhase.PING
    val unit = if (ping) stringResource(R.string.unit_ms) else state.unit.label()
    val target = if (ping) state.livePingMs ?: 0.0 else state.unit.fromMbps(state.liveMbps)
    val shown by animateFloatAsState(target.toFloat(), spring(dampingRatio = 1f, stiffness = 300f), label = "number")
    val text = when {
        target <= 0.0 -> "–"
        ping -> formatMillis(shown.toDouble().coerceAtLeast(0.0))
        else -> formatSpeed(shown.toDouble().coerceAtLeast(0.0))
    }

    BoxWithConstraints(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp)) {
        // "88.1" fills the width; "1240" is wider and has to shrink a little.
        val digits = text.sumOf { if (it.isDigit()) 1.0 else 0.5 }.toFloat()
        val number = minOf(maxWidth * 0.4f, maxHeight * 0.34f, 260.dp) * minOf(1f, 3.5f / digits)
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(
                        when (state.phase) {
                            TestPhase.PING -> R.string.metric_ping
                            TestPhase.UPLOAD -> R.string.metric_upload
                            else -> R.string.metric_download
                        },
                    ),
                    style = BigStyle.copy(fontSize = 30.dp.asText()),
                    color = ink,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                Text(measuredSoFar(state), style = MaterialTheme.typography.titleMedium, color = ink)
            }
            Spacer(Modifier.weight(1f))
            Text(
                text,
                style = NumberStyle.copy(fontSize = number.asText(), lineHeight = number.asText(), letterSpacing = (-0.035f * number.value).dp.asText()),
                color = ink,
                maxLines = 1,
                softWrap = false,
            )
            Text(unit, style = BigStyle.copy(fontSize = 26.dp.asText()), color = ink)
            Spacer(Modifier.weight(0.7f))
            Row(
                Modifier.padding(bottom = 20.dp).widthIn(max = 560.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Progress(state.progress, ink, Modifier.weight(1f))
                StopButton(ink, paper, 76.dp, onStop)
            }
        }
    }
}

@Composable
private fun measuredSoFar(state: TestUiState): String = listOfNotNull(
    state.pingMs?.let { "${stringResource(R.string.metric_ping)} ${formatMillis(it)} ${stringResource(R.string.unit_ms)}" },
    state.downloadMbps?.let { "${stringResource(R.string.metric_download)} ${formatSpeed(state.unit.fromMbps(it))}" },
).joinToString(" · ").ifEmpty { state.networkType.label() }

/** One bar per phase: ping is short, download and upload are long. */
@Composable
private fun Progress(progress: Float, ink: Color, modifier: Modifier) {
    val shown by animateFloatAsState(progress, spring(dampingRatio = 1f, stiffness = 200f), label = "progress")
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(0f to 0.1f, 0.1f to 0.55f, 0.55f to 1f).forEach { (from, to) ->
            Box(Modifier.weight(if (from == 0f) 1f else 3f).height(12.dp).clip(CircleShape).background(ink.copy(alpha = 0.22f)).drawBehind {
                val part = ((shown - from) / (to - from)).coerceIn(0f, 1f)
                if (part > 0f) drawRoundRect(ink, size = Size(size.width * part, size.height), cornerRadius = CornerRadius(size.height / 2))
            })
        }
    }
}

@Composable
private fun StopButton(container: Color, content: Color, size: Dp, onStop: (() -> Unit)?) {
    val icon: @Composable () -> Unit = {
        Icon(Icons.Rounded.Stop, contentDescription = stringResource(R.string.test_stop), tint = content, modifier = Modifier.size(36.dp))
    }
    val shapes = IconButtonDefaults.shapes(shape = IconButtonDefaults.largeSquareShape, pressedShape = IconButtonDefaults.largePressedShape)
    if (onStop == null) {
        Box(Modifier.size(size).background(container, shapes.shape), contentAlignment = Alignment.Center) { icon() }
    } else {
        FilledIconButton(onStop, shapes = shapes, colors = IconButtonDefaults.filledIconButtonColors(container, content), modifier = Modifier.size(size), content = icon)
    }
}
