package dev.flare.speedtest.ui.test

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.BloatGrade
import dev.flare.speedtest.domain.Grade
import dev.flare.speedtest.domain.Measurement
import dev.flare.speedtest.domain.NetworkType
import dev.flare.speedtest.domain.Quality
import dev.flare.speedtest.domain.SpeedUnit
import dev.flare.speedtest.domain.UseCase
import dev.flare.speedtest.ui.components.FlareCard
import dev.flare.speedtest.ui.components.SectionTitle
import dev.flare.speedtest.ui.components.ShapeIcon
import dev.flare.speedtest.ui.components.formatBytes
import dev.flare.speedtest.ui.components.formatMillis
import dev.flare.speedtest.ui.components.formatSpeed
import dev.flare.speedtest.ui.components.icon
import dev.flare.speedtest.ui.components.label
import dev.flare.speedtest.ui.theme.Flare
import dev.flare.speedtest.ui.theme.MetricColors
import dev.flare.speedtest.ui.theme.NumberStyle

private val Gap = 12.dp

/** The answer: verdict, both speeds and the latency figures. */
@Composable
fun ResultHeadline(measurement: Measurement, unit: SpeedUnit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Gap)) {
        Verdict(measurement)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SpeedBlock(DownloadIcon, stringResource(R.string.metric_download), measurement.downloadMbps, unit, Flare.palette.download, Modifier.weight(1f))
            SpeedBlock(UploadIcon, stringResource(R.string.metric_upload), measurement.uploadMbps, unit, Flare.palette.upload, Modifier.weight(1f))
        }
        LatencyRow(measurement)
    }
}

/** What the numbers mean and where they come from. */
@Composable
fun ResultDetails(measurement: Measurement, networkType: NetworkType, unit: SpeedUnit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Gap)) {
        UseCases(measurement)
        ThroughputCard(measurement, unit)
        Responsiveness(measurement)
        Facts(measurement, networkType)
        Text(
            stringResource(R.string.insight_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

private fun Grade.title() = when (this) {
    Grade.EXCELLENT -> R.string.grade_excellent
    Grade.GOOD -> R.string.grade_good
    Grade.FAIR -> R.string.grade_fair
    Grade.POOR -> R.string.grade_poor
}

private fun Grade.body() = when (this) {
    Grade.EXCELLENT -> R.string.grade_body_excellent
    Grade.GOOD -> R.string.grade_body_good
    Grade.FAIR -> R.string.grade_body_fair
    Grade.POOR -> R.string.grade_body_poor
}

private fun Grade.polygon(): RoundedPolygon = when (this) {
    Grade.EXCELLENT -> MaterialShapes.Sunny
    Grade.GOOD -> MaterialShapes.Cookie9Sided
    Grade.FAIR -> MaterialShapes.Cookie6Sided
    Grade.POOR -> MaterialShapes.Cookie4Sided
}

@Composable
private fun Grade.color(): Color = when (this) {
    Grade.EXCELLENT, Grade.GOOD -> Flare.palette.good
    Grade.FAIR -> Flare.palette.warn
    Grade.POOR -> Flare.palette.bad
}

@Composable
private fun Verdict(measurement: Measurement) {
    val score = remember(measurement) { Quality.score(measurement) }
    val grade = Quality.grade(score)
    val color = grade.color()
    val scoreText = stringResource(R.string.cd_score, score)
    val motion = MaterialTheme.motionScheme
    val pop = remember { Animatable(0f) }
    LaunchedEffect(measurement) { pop.animateTo(1f, motion.slowSpatialSpec()) }

    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(
            Modifier
                .size(88.dp)
                .graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                }
                .semantics(mergeDescendants = true) { contentDescription = scoreText },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(88.dp).graphicsLayer { rotationZ = (pop.value - 1f) * 120f }.background(color, grade.polygon().toShape()))
            Text("$score", style = MaterialTheme.typography.headlineMedium.merge(NumberStyle), color = MaterialTheme.colorScheme.surface)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(grade.title()), style = MaterialTheme.typography.headlineSmallEmphasized)
            Text(stringResource(grade.body()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SpeedBlock(icon: ImageVector, label: String, mbps: Double, unit: SpeedUnit, metric: MetricColors, modifier: Modifier) {
    Surface(
        modifier.semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = metric.container,
        contentColor = metric.onContainer,
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(label, style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.height(20.dp))
            Text(
                formatSpeed(unit.fromMbps(mbps)),
                style = NumberStyle.copy(lineHeight = 52.sp),
                autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = 48.sp),
                maxLines = 1,
                softWrap = false,
            )
            Text(unit.label(), style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun LatencyRow(m: Measurement) {
    val busy = listOfNotNull(m.downloadLoadedMs, m.uploadLoadedMs).maxOrNull()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LatencyTile(stringResource(R.string.metric_ping), m.pingMs, Modifier.weight(1f))
        LatencyTile(stringResource(R.string.metric_jitter), m.jitterMs, Modifier.weight(1f))
        busy?.let { LatencyTile(stringResource(R.string.metric_ping_busy), it, Modifier.weight(1f)) }
    }
}

@Composable
private fun LatencyTile(label: String, ms: Double, modifier: Modifier) {
    Surface(modifier.semantics(mergeDescendants = true) {}, shape = MaterialTheme.shapes.largeIncreased, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = Flare.palette.latency.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(formatMillis(ms), style = MaterialTheme.typography.titleLarge.merge(NumberStyle), modifier = Modifier.alignByBaseline(), maxLines = 1)
                Text(
                    stringResource(R.string.unit_ms),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
    }
}

private fun UseCase.icon(): ImageVector = when (this) {
    UseCase.BROWSING -> Icons.Rounded.Language
    UseCase.STREAMING_HD -> Icons.Rounded.Hd
    UseCase.STREAMING_4K -> Icons.Rounded.LiveTv
    UseCase.VIDEO_CALLS -> Icons.Rounded.VideoCall
    UseCase.GAMING -> Icons.Rounded.SportsEsports
    UseCase.CLOUD_BACKUP -> Icons.Rounded.Backup
}

private fun UseCase.label() = when (this) {
    UseCase.BROWSING -> R.string.usecase_browsing
    UseCase.STREAMING_HD -> R.string.usecase_hd
    UseCase.STREAMING_4K -> R.string.usecase_4k
    UseCase.VIDEO_CALLS -> R.string.usecase_calls
    UseCase.GAMING -> R.string.usecase_gaming
    UseCase.CLOUD_BACKUP -> R.string.usecase_backup
}

@Composable
private fun UseCases(measurement: Measurement) {
    FlareCard {
        Text(stringResource(R.string.usecases_title), style = MaterialTheme.typography.titleMedium)
        UseCase.entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { UseCaseTile(it, Quality.isSuitable(it, measurement), Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun UseCaseTile(useCase: UseCase, ok: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val state = stringResource(if (ok) R.string.usecase_ok else R.string.usecase_not_ok)
    Column(
        modifier.padding(vertical = 4.dp).semantics(mergeDescendants = true) { stateDescription = state },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box {
            ShapeIcon(
                useCase.icon(),
                container = if (ok) colors.secondaryContainer else colors.surfaceContainerHighest,
                content = if (ok) colors.onSecondaryContainer else colors.onSurfaceVariant,
                polygon = if (ok) MaterialShapes.Cookie9Sided else MaterialShapes.Square,
                size = 56.dp,
            )
            Box(
                Modifier.align(Alignment.BottomEnd).size(20.dp).background(if (ok) Flare.palette.good else colors.outline, MaterialShapes.Circle.toShape()),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (ok) Icons.Rounded.Check else Icons.Rounded.Close, contentDescription = null, tint = colors.surface, modifier = Modifier.size(14.dp))
            }
        }
        Text(stringResource(useCase.label()), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }
}

private fun BloatGrade.text() = if (this == BloatGrade.A_PLUS) "A+" else name

@Composable
private fun BloatGrade.color(): Color = when (this) {
    BloatGrade.A_PLUS, BloatGrade.A -> Flare.palette.good
    BloatGrade.B, BloatGrade.C -> Flare.palette.warn
    BloatGrade.D, BloatGrade.F -> Flare.palette.bad
}

/** How much the ping grows while the line is busy ("bufferbloat"), as a school grade. */
@Composable
private fun Responsiveness(measurement: Measurement) {
    val increase = Quality.latencyIncrease(measurement) ?: return
    val grade = Quality.bloatGrade(increase)
    FlareCard {
        Row(
            Modifier.semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.size(56.dp).background(grade.color(), MaterialShapes.Cookie4Sided.toShape()), contentAlignment = Alignment.Center) {
                Text(grade.text(), color = MaterialTheme.colorScheme.surface, style = MaterialTheme.typography.titleLargeEmphasized)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.bloat_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(
                        when (grade) {
                            BloatGrade.A_PLUS, BloatGrade.A -> R.string.bloat_body_good
                            BloatGrade.B, BloatGrade.C -> R.string.bloat_body_ok
                            else -> R.string.bloat_body_bad
                        },
                        formatMillis(increase),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private class Fact(val icon: ImageVector, val label: String, val value: String)

@Composable
private fun Facts(measurement: Measurement, networkType: NetworkType) {
    val info = measurement.info
    val server = info?.serverCity?.let { city -> info.serverCode?.let { "$city ($it)" } ?: city } ?: info?.serverCode
    val facts = listOfNotNull(
        Fact(networkType.icon(), stringResource(R.string.fact_network), networkType.label()),
        info?.isp?.let { Fact(Icons.Rounded.Business, stringResource(R.string.fact_provider), it) },
        server?.let { Fact(Icons.Rounded.Dns, stringResource(R.string.fact_server), "Cloudflare · $it") },
        measurement.dataBytes.takeIf { it > 0 }?.let { Fact(Icons.Rounded.DataUsage, stringResource(R.string.fact_data), formatBytes(it)) },
    )
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        SectionTitle(stringResource(R.string.facts_title))
        facts.forEachIndexed { index, fact ->
            SegmentedListItem(
                shapes = ListItemDefaults.segmentedShapes(index, facts.size),
                colors = ListItemDefaults.segmentedColors(containerColor = colors.surfaceContainer),
                leadingContent = { ShapeIcon(fact.icon, colors.surfaceContainerHighest, colors.onSurfaceVariant, size = 40.dp) },
                supportingContent = { Text(fact.label) },
            ) { Text(fact.value) }
        }
    }
}
