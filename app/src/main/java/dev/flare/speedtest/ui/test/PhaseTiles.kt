package dev.flare.speedtest.ui.test

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.NetworkPing
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.TestPhase
import dev.flare.speedtest.ui.components.formatMillis
import dev.flare.speedtest.ui.components.formatSpeed
import dev.flare.speedtest.ui.components.label
import dev.flare.speedtest.ui.theme.Flare
import dev.flare.speedtest.ui.theme.MetricColors
import dev.flare.speedtest.ui.theme.NumberStyle

internal val PingIcon = Icons.Rounded.NetworkPing
internal val DownloadIcon = Icons.Rounded.ArrowDownward
internal val UploadIcon = Icons.Rounded.ArrowUpward

/** Ping, download and upload side by side. The running one grows, rounds off and lights up. */
@Composable
fun PhaseTiles(state: TestUiState, modifier: Modifier = Modifier) {
    val palette = Flare.palette
    fun speed(done: Double?, phase: TestPhase) =
        (done ?: state.liveMbps.takeIf { state.phase == phase && it > 0 })?.let { formatSpeed(state.unit.fromMbps(it)) }

    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PhaseTile(
            PingIcon, stringResource(R.string.metric_ping), (state.pingMs ?: state.livePingMs)?.let { formatMillis(it) },
            stringResource(R.string.unit_ms), palette.latency, state.phase, TestPhase.PING,
        )
        PhaseTile(
            DownloadIcon, stringResource(R.string.metric_download), speed(state.downloadMbps, TestPhase.DOWNLOAD),
            state.unit.label(), palette.download, state.phase, TestPhase.DOWNLOAD,
        )
        PhaseTile(
            UploadIcon, stringResource(R.string.metric_upload), speed(state.uploadMbps, TestPhase.UPLOAD),
            state.unit.label(), palette.upload, state.phase, TestPhase.UPLOAD,
        )
    }
}

@Composable
private fun RowScope.PhaseTile(
    icon: ImageVector,
    label: String,
    value: String?,
    unit: String,
    metric: MetricColors,
    current: TestPhase,
    phase: TestPhase,
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val active = current == phase
    val weight by animateFloatAsState(if (active) 1.3f else 1f, motion.defaultSpatialSpec(), label = "weight")
    val corner by animateDpAsState(if (active) 36.dp else 20.dp, motion.defaultSpatialSpec(), label = "corner")
    val container by animateColorAsState(if (active) metric.container else colors.surfaceContainer, motion.defaultEffectsSpec(), label = "container")
    val content by animateColorAsState(if (active) metric.onContainer else colors.onSurface, motion.defaultEffectsSpec(), label = "content")
    Surface(
        Modifier.weight(weight.coerceAtLeast(0.1f)).semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        color = container,
        contentColor = content,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(icon, contentDescription = null, tint = if (active) content else metric.accent, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value ?: "–", style = MaterialTheme.typography.titleLarge.merge(NumberStyle), maxLines = 1, softWrap = false)
            Text(unit, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}
