package dev.flare.speedtest.ui.test

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.BloatGrade
import dev.flare.speedtest.domain.Measurement
import dev.flare.speedtest.domain.NetworkType
import dev.flare.speedtest.domain.Quality
import dev.flare.speedtest.domain.SpeedUnit
import dev.flare.speedtest.domain.TestPhase
import dev.flare.speedtest.domain.UseCase
import dev.flare.speedtest.domain.transferCsv
import dev.flare.speedtest.ui.components.formatBytes
import dev.flare.speedtest.ui.components.formatDuration
import dev.flare.speedtest.ui.components.formatMillis
import dev.flare.speedtest.ui.components.formatSpeed
import dev.flare.speedtest.ui.components.label
import dev.flare.speedtest.ui.components.rememberCsvExport
import dev.flare.speedtest.ui.theme.NumberStyle
import dev.flare.speedtest.ui.theme.Paint

private const val MB = 1_000_000L
private const val GB = 1_000 * MB

/** What an opened card tells beyond its number. The blocks rise one after the other with [fraction]. */
@Composable
internal fun ColumnScope.ResultDetails(metric: Metric, m: Measurement, networkType: NetworkType, unit: SpeedUnit, paint: Paint, fraction: State<Float>) {
    val ms = stringResource(R.string.unit_ms)
    var order = 0
    @Composable
    fun rise(): Modifier {
        val index = remember { order }.also { order++ }
        return Modifier.fillMaxWidth().graphicsLayer {
            val t = ((fraction.value - 0.25f - 0.07f * index) / 0.4f).coerceIn(0f, 1f)
            alpha = t
            translationY = (1f - t) * 64.dp.toPx()
        }
    }
    when (metric) {
        Metric.DOWNLOAD, Metric.UPLOAD -> {
            val down = metric == Metric.DOWNLOAD
            val mbps = if (down) m.downloadMbps else m.uploadMbps
            val series = if (down) m.downloadSeries else m.uploadSeries
            // Records of the former "Full" test have no curve, but their single transfers make one.
            val curve = series.ifEmpty { m.samples.filter { it.phase == if (down) TestPhase.DOWNLOAD else TestPhase.UPLOAD }.mapNotNull { it.mbps?.toFloat() } }
            if (curve.size > 2) SpeedBars(curve, unit, paint, fraction, rise())
            Tiles(
                listOfNotNull(
                    curve.maxOrNull()?.let { Tile(stringResource(R.string.detail_peak), formatSpeed(unit.fromMbps(it.toDouble())), unit.label()) },
                    Quality.stability(series)?.let { Tile(stringResource(R.string.detail_stability), "$it", "%") },
                    (if (down) m.downloadLoadedMs else m.uploadLoadedMs)?.let { Tile(stringResource(R.string.detail_ping_meanwhile), formatMillis(it), ms) },
                ),
                paint, rise(),
            )
            Block(stringResource(R.string.detail_takes), paint, rise()) {
                val examples = if (down) {
                    listOf(R.string.example_album to 100 * MB, R.string.example_movie to 4 * GB, R.string.example_game to 60 * GB)
                } else {
                    listOf(R.string.example_photos to 80 * MB, R.string.example_video to 500 * MB, R.string.example_backup to 20 * GB)
                }
                examples.forEach { (name, bytes) ->
                    // The size never breaks in the middle.
                    Line("${stringResource(name)} (${formatBytes(bytes)})".replace(Regex(" (?=\\S+\\)$)"), "\u00A0"), Quality.secondsFor(bytes, mbps)?.let { formatDuration(it) } ?: "–")
                }
            }
            val cases = if (down) listOf(UseCase.BROWSING, UseCase.STREAMING_HD, UseCase.STREAMING_4K) else listOf(UseCase.VIDEO_CALLS, UseCase.CLOUD_BACKUP)
            Suitable(cases, m, paint, rise())
            if (down && m.samples.isNotEmpty()) {
                val export = rememberCsvExport()
                Button(
                    onClick = { export("flare-transfers.csv") { transferCsv(m.samples) } },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(paint.ink, paint.fill),
                    modifier = rise().height(56.dp),
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null)
                    Text(stringResource(R.string.export_transfers), modifier = Modifier.padding(start = 8.dp))
                }
            }
        }

        Metric.PING -> {
            val increase = Quality.latencyIncrease(m)
            if (increase != null) PingBars(m, paint, fraction, rise())
            Tiles(
                listOfNotNull(
                    Tile(stringResource(R.string.metric_jitter), formatMillis(m.jitterMs), ms),
                    increase?.let { Tile(stringResource(R.string.detail_reaction), Quality.bloatGrade(it).text(), "") },
                ),
                paint, rise(),
            )
            Suitable(listOf(UseCase.GAMING, UseCase.VIDEO_CALLS), m, paint, rise())
            Block(stringResource(R.string.facts_title), paint, rise()) {
                val info = m.info
                val server = info?.serverCity?.let { city -> info.serverCode?.let { "$city ($it)" } ?: city } ?: info?.serverCode
                Line(stringResource(R.string.fact_network), networkType.label(), longValue = true)
                info?.isp?.let { Line(stringResource(R.string.fact_provider), it, longValue = true) }
                server?.let { Line(stringResource(R.string.fact_server), "Cloudflare, $it", longValue = true) }
                if (m.dataBytes > 0) Line(stringResource(R.string.fact_data), formatBytes(m.dataBytes))
            }
        }
    }
}

private fun BloatGrade.text() = if (this == BloatGrade.A_PLUS) "A+" else name

/** A step darker (or lighter) than the card itself. */
private val Paint.tile get() = lerp(fill, ink, 0.10f)

@Composable
private fun Block(title: String?, paint: Paint, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier, shape = RoundedCornerShape(32.dp), color = paint.tile, contentColor = paint.ink) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun Line(label: String, value: String, longValue: Boolean = false) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End, modifier = if (longValue) Modifier.weight(1.4f) else Modifier)
    }
}

private class Tile(val label: String, val value: String, val unit: String)

@Composable
private fun Tiles(tiles: List<Tile>, paint: Paint, modifier: Modifier) {
    if (tiles.isEmpty()) return
    if (LocalDensity.current.fontScale > 1.15f) {
        // Three columns are too narrow for large text.
        Block(null, paint, modifier) { tiles.forEach { Line(it.label, "${it.value} ${it.unit}".trim()) } }
        return
    }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        // All numbers share one size, small enough for the widest to fit its tile.
        val room = (maxWidth - 8.dp * (tiles.size - 1)) / tiles.size - 32.dp
        val widest = remember(tiles.map { it.value }, density) {
            with(density) { tiles.maxOf { measurer.measure(it.value, NumberStyle.copy(fontSize = 30.dp.toSp()), softWrap = false).size.width }.toDp() }
        }
        val number = 30.dp * (room / widest).coerceIn(0.4f, 1f)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tiles.forEach { tile ->
                Surface(
                    Modifier.weight(1f).fillMaxHeight().semantics(mergeDescendants = true) {},
                    shape = RoundedCornerShape(32.dp), color = paint.tile, contentColor = paint.ink,
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Text(tile.label, style = MaterialTheme.typography.labelLarge)
                        Column {
                            Text(tile.value, style = NumberStyle.copy(fontSize = number.asText(), lineHeight = 34.dp.asText()), maxLines = 1, softWrap = false)
                            Text(tile.unit.ifEmpty { " " }, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Suitable(cases: List<UseCase>, m: Measurement, paint: Paint, modifier: Modifier) {
    Block(stringResource(R.string.usecases_title), paint, modifier) {
        cases.forEach { case ->
            val ok = Quality.isSuitable(case, m)
            val state = stringResource(if (ok) R.string.usecase_ok else R.string.usecase_not_ok)
            Row(
                Modifier.fillMaxWidth().semantics(mergeDescendants = true) { stateDescription = state },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Filled for yes, hollow for no: readable without telling colours apart.
                Box(Modifier.size(32.dp).background(if (ok) paint.ink else lerp(paint.tile, paint.ink, 0.14f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(if (ok) Icons.Rounded.Check else Icons.Rounded.Close, contentDescription = null, tint = if (ok) paint.fill else paint.ink, modifier = Modifier.size(20.dp))
                }
                Text(stringResource(case.label()), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (!ok) Text(state, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private fun UseCase.label() = when (this) {
    UseCase.BROWSING -> R.string.usecase_browsing
    UseCase.STREAMING_HD -> R.string.usecase_hd
    UseCase.STREAMING_4K -> R.string.usecase_4k
    UseCase.VIDEO_CALLS -> R.string.usecase_calls
    UseCase.GAMING -> R.string.usecase_gaming
    UseCase.CLOUD_BACKUP -> R.string.usecase_backup
}

/** The speed over the course of the test as chunky bars. */
@Composable
private fun SpeedBars(series: List<Float>, unit: SpeedUnit, paint: Paint, fraction: State<Float>, modifier: Modifier) {
    val bars = remember(series) { series.averagedTo(20) }
    val max = bars.max().coerceAtLeast(0.001f)
    Block(stringResource(R.string.detail_course), paint, modifier) {
        Canvas(Modifier.fillMaxWidth().height(132.dp).clearAndSetSemantics {}) {
            val gap = 5.dp.toPx()
            val slot = (size.width + gap) / bars.size
            val width = minOf(slot - gap, 40.dp.toPx())
            bars.forEachIndexed { i, value ->
                val grow = ((fraction.value - 0.3f - 0.015f * i) / 0.4f).coerceIn(0f, 1f)
                val height = (size.height * value / max * grow).coerceAtLeast(width)
                drawRoundRect(paint.ink, Offset(i * slot + (slot - gap - width) / 2, size.height - height), Size(width, height), CornerRadius(width / 2))
            }
        }
    }
}

/** Shrinks a curve to [count] averaged steps; shorter curves stay as they are. */
internal fun List<Float>.averagedTo(count: Int): List<Float> =
    if (size <= count) this else List(count) { i -> subList(i * size / count, (i + 1) * size / count).average().toFloat() }

/** Ping at rest next to the ping while the line is busy. */
@Composable
private fun PingBars(m: Measurement, paint: Paint, fraction: State<Float>, modifier: Modifier) {
    val rows = listOfNotNull(
        R.string.detail_idle to m.pingMs,
        m.downloadLoadedMs?.let { R.string.detail_while_down to it },
        m.uploadLoadedMs?.let { R.string.detail_while_up to it },
    )
    val max = rows.maxOf { it.second }.coerceAtLeast(1.0)
    val increase = Quality.latencyIncrease(m) ?: 0.0
    Block(stringResource(R.string.bloat_title), paint, modifier) {
        rows.forEach { (label, ms) ->
            Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Line(stringResource(label), "${formatMillis(ms)} ${stringResource(R.string.unit_ms)}")
                Canvas(Modifier.fillMaxWidth().height(16.dp)) {
                    val grow = ((fraction.value - 0.35f) / 0.5f).coerceIn(0f, 1.2f)
                    val width = (size.width * (ms / max).toFloat() * grow).coerceIn(size.height, size.width)
                    drawRoundRect(lerp(paint.tile, paint.ink, 0.12f), cornerRadius = CornerRadius(size.height / 2))
                    drawRoundRect(paint.ink, size = Size(width, size.height), cornerRadius = CornerRadius(size.height / 2))
                }
            }
        }
        Text(
            stringResource(
                when (Quality.bloatGrade(increase)) {
                    BloatGrade.A_PLUS, BloatGrade.A -> R.string.bloat_body_good
                    BloatGrade.B, BloatGrade.C -> R.string.bloat_body_ok
                    else -> R.string.bloat_body_bad
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
