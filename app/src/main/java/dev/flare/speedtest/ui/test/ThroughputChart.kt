package dev.flare.speedtest.ui.test

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.Measurement
import dev.flare.speedtest.domain.SpeedUnit
import dev.flare.speedtest.domain.TestPhase
import dev.flare.speedtest.ui.components.FlareCard
import dev.flare.speedtest.ui.components.formatSpeed
import dev.flare.speedtest.ui.components.label
import dev.flare.speedtest.ui.history.niceCeiling
import dev.flare.speedtest.ui.theme.Flare

/** Records of the former "Full" test have no curve, but their single transfers make one. */
private fun Measurement.curve(phase: TestPhase): List<Float> =
    (if (phase == TestPhase.DOWNLOAD) downloadSeries else uploadSeries)
        .ifEmpty { samples.filter { it.phase == phase }.mapNotNull { it.mbps?.toFloat() } }

@Composable
fun ThroughputCard(measurement: Measurement, unit: SpeedUnit, modifier: Modifier = Modifier) {
    val download = measurement.curve(TestPhase.DOWNLOAD)
    val upload = measurement.curve(TestPhase.UPLOAD)
    if (download.size > 1 || upload.size > 1) ThroughputCard(download, upload, unit, modifier)
}

/** Speed over the course of the test, so you can see how steady the link is. */
@Composable
fun ThroughputCard(download: List<Float>, upload: List<Float>, unit: SpeedUnit, modifier: Modifier = Modifier) {
    val palette = Flare.palette
    val colors = MaterialTheme.colorScheme
    val max = unit.toMbps(niceCeiling(unit.fromMbps((download + upload).maxOrNull()?.toDouble() ?: 1.0))).toFloat()
    FlareCard(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.chart_speed_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Legend(palette.download.accent, stringResource(R.string.metric_download))
            Legend(palette.upload.accent, stringResource(R.string.metric_upload))
        }
        Box(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            Canvas(Modifier.fillMaxWidth().height(120.dp)) {
                for (i in 0..2) {
                    val y = 1f + (size.height - 2f) * i / 2f
                    drawLine(colors.outlineVariant.copy(alpha = 0.6f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }
                drawCurve(download, max, palette.download.accent)
                drawCurve(upload, max, palette.upload.accent)
            }
            Text(
                "${formatSpeed(unit.fromMbps(max.toDouble()))} ${unit.label()}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.background(colors.surfaceContainer),
            )
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun DrawScope.drawCurve(values: List<Float>, max: Float, color: Color) {
    if (values.size < 2) return
    val inset = 2.dp.toPx()
    fun x(i: Int) = inset + (size.width - 2 * inset) * i / (values.size - 1)
    fun y(v: Float) = size.height - inset - (v / max).coerceIn(0f, 1f) * (size.height - 2 * inset)
    val line = Path().apply {
        moveTo(x(0), y(values[0]))
        for (i in 1 until values.size) {
            val mid = (x(i - 1) + x(i)) / 2f
            cubicTo(mid, y(values[i - 1]), mid, y(values[i]), x(i), y(values[i]))
        }
    }
    val area = Path().apply {
        addPath(line)
        lineTo(x(values.lastIndex), size.height)
        lineTo(x(0), size.height)
        close()
    }
    drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.28f), color.copy(alpha = 0f))))
    drawPath(line, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}
