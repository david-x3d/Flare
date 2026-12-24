package dev.flare.speedtest.ui.test

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.SpeedUnit
import dev.flare.speedtest.domain.TestPhase
import dev.flare.speedtest.ui.components.formatMillis
import dev.flare.speedtest.ui.components.formatSpeed
import dev.flare.speedtest.ui.components.label
import dev.flare.speedtest.ui.theme.Flare
import dev.flare.speedtest.ui.theme.FlarePalette
import dev.flare.speedtest.ui.theme.MetricColors
import dev.flare.speedtest.ui.theme.NumberStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val START_ANGLE = 140f
private const val SWEEP_ANGLE = 260f

/** Waves around a full circle. */
private const val WAVES = 24

/** Labelled speeds in Mbit/s; a subset of the ticks of [GaugeScale]. */
private val LabelledMbps = listOf(0.0, 10.0, 50.0, 250.0, 1000.0)

internal fun FlarePalette.of(phase: TestPhase): MetricColors = when (phase) {
    TestPhase.PING -> latency
    TestPhase.UPLOAD -> upload
    else -> download
}

/** Live reading inside a wavy arc: the arc shows the speed, its wave that data is flowing. */
@Composable
fun SpeedGauge(state: TestUiState, size: Dp, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val accent by animateColorAsState(Flare.palette.of(state.phase).accent, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "accent")
    val fraction = animateFloatAsState(
        if (state.phase == TestPhase.PING) 0f else GaugeScale.fraction(state.liveMbps),
        spring(dampingRatio = 0.8f, stiffness = 120f),
        label = "arc",
    )
    val flow = rememberInfiniteTransition(label = "wave")
        .animateFloat(0f, 2f * PI.toFloat(), infiniteRepeatable(tween(1_100, easing = LinearEasing)), label = "flow")
    val track = colors.surfaceContainerHighest
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelMedium
    val labels = remember(state.unit, labelStyle) { LabelledMbps.map { measurer.measure(tickLabel(it, state.unit), labelStyle) } }
    val phaseName = stringResource(state.phase.title())

    Box(
        modifier.size(size).clearAndSetSemantics {
            contentDescription = phaseName
            liveRegion = LiveRegionMode.Polite
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 14.dp.toPx()
            val amplitude = 4.dp.toPx()
            val radius = this.size.minDimension / 2f - stroke / 2f - amplitude
            val sweep = SWEEP_ANGLE * fraction.value
            // Room between the active arc and the track, like every Material 3 progress indicator.
            val gap = Math.toDegrees(((stroke + 6.dp.toPx()) / radius).toDouble()).toFloat()
            val trackStart = if (sweep > 1f) sweep + gap else 0f

            if (trackStart < SWEEP_ANGLE) {
                drawArc(
                    track, START_ANGLE + trackStart, SWEEP_ANGLE - trackStart, false,
                    Offset(center.x - radius, center.y - radius), Size(radius * 2, radius * 2),
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
            if (sweep > 1f) {
                drawPath(
                    wavyArc(radius, sweep, amplitude * (sweep / 20f).coerceAtMost(1f), flow.value),
                    accent,
                    style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            LabelledMbps.forEachIndexed { index, mbps ->
                val layout = labels[index]
                val angle = Math.toRadians((START_ANGLE + SWEEP_ANGLE * GaugeScale.fraction(mbps)).toDouble())
                val at = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (radius - 30.dp.toPx())
                drawText(layout, colors.onSurfaceVariant, at - Offset(layout.size.width / 2f, layout.size.height / 2f))
            }
        }
        Reading(state, size, phaseName, accent)
    }
}

private fun DrawScope.wavyArc(radius: Float, sweep: Float, amplitude: Float, phase: Float) = Path().apply {
    val steps = (sweep / 1.5f).toInt().coerceAtLeast(2)
    for (i in 0..steps) {
        val degrees = sweep * i / steps
        val r = radius + amplitude * sin(Math.toRadians(degrees.toDouble()).toFloat() * WAVES - phase)
        val angle = Math.toRadians((START_ANGLE + degrees).toDouble()).toFloat()
        val x = center.x + r * cos(angle)
        val y = center.y + r * sin(angle)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
}

private fun tickLabel(mbps: Double, unit: SpeedUnit): String {
    val v = unit.fromMbps(mbps)
    return if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.getDefault(), "%.1f", v).removeSuffix(".0").removeSuffix(",0")
}

internal fun TestPhase.title(): Int = when (this) {
    TestPhase.PING -> R.string.running_ping
    TestPhase.UPLOAD -> R.string.running_upload
    else -> R.string.running_download
}

@Composable
private fun Reading(state: TestUiState, size: Dp, phaseName: String, accent: androidx.compose.ui.graphics.Color) {
    val ping = state.phase == TestPhase.PING
    val value = if (ping) state.livePingMs else state.unit.fromMbps(state.liveMbps).takeIf { it > 0 }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(phaseName, style = MaterialTheme.typography.titleMedium, color = accent)
        if (value == null) {
            LoadingIndicator(color = accent, modifier = Modifier.size(size * 0.24f))
        } else {
            val shown by animateFloatAsState(value.toFloat(), spring(dampingRatio = 1f, stiffness = 300f), label = "number")
            val v = shown.coerceAtLeast(0f).toDouble()
            Text(
                if (ping) formatMillis(v) else formatSpeed(v),
                style = NumberStyle.copy(fontSize = (size.value * 0.2f).sp, lineHeight = (size.value * 0.23f).sp),
                maxLines = 1,
                softWrap = false,
            )
            Text(
                if (ping) stringResource(R.string.unit_ms) else state.unit.label(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
