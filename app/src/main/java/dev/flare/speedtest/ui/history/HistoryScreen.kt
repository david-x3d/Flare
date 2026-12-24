package dev.flare.speedtest.ui.history

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.NetworkType
import dev.flare.speedtest.domain.SpeedTestRecord
import dev.flare.speedtest.domain.SpeedUnit
import dev.flare.speedtest.domain.historyCsv
import dev.flare.speedtest.ui.components.ChoiceOption
import dev.flare.speedtest.ui.components.ConnectedChoice
import dev.flare.speedtest.ui.components.SectionTitle
import dev.flare.speedtest.ui.components.ShapeIcon
import dev.flare.speedtest.ui.components.StageButton
import dev.flare.speedtest.ui.components.SystemBars
import dev.flare.speedtest.ui.components.formatMillis
import dev.flare.speedtest.ui.components.formatSpeed
import dev.flare.speedtest.ui.components.icon
import dev.flare.speedtest.ui.components.label
import dev.flare.speedtest.ui.components.rememberCsvExport
import dev.flare.speedtest.ui.test.Metric
import dev.flare.speedtest.ui.test.asText
import dev.flare.speedtest.ui.theme.BigStyle
import dev.flare.speedtest.ui.theme.Flare
import dev.flare.speedtest.ui.theme.NumberStyle
import dev.flare.speedtest.ui.theme.Stage
import java.text.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date

enum class Period(val days: Long?) { WEEK(7), MONTH(30), ALL(null) }

private val PageWidth = 640.dp
private const val MAX_BARS = 24

@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onBack: () -> Unit,
    onOpen: (SpeedTestRecord) -> Unit,
    onDelete: (SpeedTestRecord) -> Unit,
    onClear: () -> Unit,
    onRunTest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = Flare.palette
    var confirmClear by remember { mutableStateOf(false) }
    var period by rememberSaveable { mutableStateOf(Period.ALL) }
    var network by rememberSaveable { mutableStateOf<NetworkType?>(null) }
    var metric by rememberSaveable { mutableStateOf(Metric.DOWNLOAD) }
    val types = remember(state.records) { state.records.map { it.networkType }.distinct().sortedBy { it.ordinal } }
    // The filter may outlive the last test of its network type.
    val activeNetwork = network?.takeIf { it in types }
    val visible = remember(state.records, period, activeNetwork) {
        val oldest = period.days?.let { System.currentTimeMillis() - it * 86_400_000L } ?: 0L
        state.records.filter { it.timestampMillis >= oldest && (activeNetwork == null || it.networkType == activeNetwork) }
    }
    val exportCsv = rememberCsvExport()

    if (!state.loading && state.records.isEmpty()) {
        EmptyHistory(onBack, onRunTest, modifier)
        return
    }

    val target = palette.stage(
        when (metric) {
            Metric.DOWNLOAD -> palette.download
            Metric.UPLOAD -> palette.upload
            Metric.PING -> palette.ping
        },
    )
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val back by animateColorAsState(target.back, effects, label = "back")
    val front by animateColorAsState(target.front, effects, label = "front")
    val stage = Stage(back, front)
    SystemBars(stage.back, MaterialTheme.colorScheme.surface)

    // Opaque, or the start screen shows through while this page slides in.
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        // The bar stays put while the coloured block below it scrolls away.
        Row(
            Modifier.fillMaxWidth().background(stage.back).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StageButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), stage.shade, stage.front, onClick = onBack)
            Text(stringResource(R.string.history_title), style = MaterialTheme.typography.titleLargeEmphasized, color = stage.front, modifier = Modifier.weight(1f).padding(start = 6.dp))
            StageButton(Icons.Rounded.FileDownload, stringResource(R.string.history_export), stage.shade, stage.front, enabled = visible.isNotEmpty()) {
                exportCsv("flare-results-${LocalDate.now()}.csv") { historyCsv(visible) }
            }
            StageButton(Icons.Rounded.DeleteSweep, stringResource(R.string.history_clear_all), stage.shade, stage.front, enabled = visible.isNotEmpty()) { confirmClear = true }
        }
        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.size(64.dp)) }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                item(key = "overview") { Overview(visible, state.unit, metric, { metric = it }, stage, onOpen) }
                item(key = "filters") { Filters(types, period, { period = it }, activeNetwork, { network = it }, Modifier.widthIn(max = PageWidth)) }
                records(visible, state.unit, onOpen, onDelete)
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            icon = { Icon(Icons.Rounded.DeleteSweep, contentDescription = null) },
            title = { Text(stringResource(R.string.history_clear_title)) },
            text = { Text(stringResource(R.string.history_clear_message)) },
            confirmButton = {
                Button(
                    onClick = { onClear(); confirmClear = false },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError),
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

/** The average as one big number and the latest tests as bars; tapping a bar opens its test. */
@Composable
private fun Overview(records: List<SpeedTestRecord>, unit: SpeedUnit, metric: Metric, onMetric: (Metric) -> Unit, stage: Stage, onOpen: (SpeedTestRecord) -> Unit) {
    fun valueOf(record: SpeedTestRecord) = when (metric) {
        Metric.DOWNLOAD -> unit.fromMbps(record.measurement.downloadMbps)
        Metric.UPLOAD -> unit.fromMbps(record.measurement.uploadMbps)
        Metric.PING -> record.measurement.pingMs
    }
    fun format(value: Double) = if (metric == Metric.PING) formatMillis(value) else formatSpeed(value)
    val unitText = if (metric == Metric.PING) stringResource(R.string.unit_ms) else unit.label()
    val latest = remember(records) { records.take(MAX_BARS).reversed() }

    Box(
        Modifier.fillMaxWidth().background(stage.back, RoundedCornerShape(bottomStart = 44.dp, bottomEnd = 44.dp)).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = PageWidth).padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp)) {
            ConnectedChoice(
                Metric.entries.map { ChoiceOption(it, stringResource(it.label)) }, metric, onMetric,
                colors = ToggleButtonDefaults.colors(
                    containerColor = stage.shade, contentColor = stage.front, checkedContainerColor = stage.front, checkedContentColor = stage.back,
                ),
            )
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.stats_average), style = MaterialTheme.typography.titleMedium, color = stage.front)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Text(
                    if (records.isEmpty()) "–" else format(records.map(::valueOf).average()),
                    style = NumberStyle.copy(fontSize = 84.dp.asText(), lineHeight = 88.dp.asText(), letterSpacing = (-2.5).dp.asText()),
                    color = stage.front, maxLines = 1, softWrap = false, modifier = Modifier.alignByBaseline(),
                )
                Text(unitText, style = BigStyle.copy(fontSize = 22.dp.asText()), color = stage.front, modifier = Modifier.alignByBaseline())
            }
            if (records.isNotEmpty()) {
                val values = records.map(::valueOf)
                val best = if (metric == Metric.PING) values.min() else values.max()
                Text(
                    stringResource(R.string.stats_summary, pluralStringResource(R.plurals.tests_count, records.size, records.size), format(best), unitText),
                    style = MaterialTheme.typography.titleSmall, color = stage.front,
                )
            }
            if (latest.size > 1) {
                Spacer(Modifier.height(20.dp))
                Bars(latest.map(::valueOf), stage, metric) { onOpen(latest[it]) }
            }
        }
    }
}

@Composable
private fun Bars(values: List<Double>, stage: Stage, key: Any, onClick: (Int) -> Unit) {
    val grow = remember { Animatable(0f) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(key, values.size) {
        grow.snapTo(0f)
        grow.animateTo(1f, spec)
    }
    val max = values.max().coerceAtLeast(0.001)
    // The list below offers the same tests to screen readers.
    Canvas(
        Modifier.fillMaxWidth().height(128.dp).clearAndSetSemantics {}.pointerInput(values) {
            detectTapGestures { onClick((it.x / size.width * values.size).toInt().coerceIn(values.indices)) }
        },
    ) {
        val slot = size.width / values.size
        val width = minOf(slot * 0.74f, 40.dp.toPx())
        values.forEachIndexed { i, value ->
            val height = (size.height * (value / max).toFloat() * grow.value).coerceIn(width, size.height)
            val color = if (i == values.lastIndex) stage.front else lerp(stage.back, stage.front, 0.55f)
            drawRoundRect(color, Offset(slot * i + (slot - width) / 2, size.height - height), Size(width, height), CornerRadius(width / 2))
        }
    }
}

@Composable
private fun Filters(
    types: List<NetworkType>,
    period: Period,
    onPeriod: (Period) -> Unit,
    network: NetworkType?,
    onNetwork: (NetworkType?) -> Unit,
    modifier: Modifier,
) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Period.entries.forEach {
            FilterChip(
                selected = it == period, onClick = { onPeriod(it) },
                label = { Text(stringResource(when (it) { Period.WEEK -> R.string.period_7d; Period.MONTH -> R.string.period_30d; Period.ALL -> R.string.period_all })) },
            )
        }
        if (types.size > 1) {
            Spacer(Modifier.size(4.dp))
            types.forEach { type ->
                FilterChip(
                    selected = network == type,
                    onClick = { onNetwork(if (network == type) null else type) },
                    label = { Text(type.label()) },
                    leadingIcon = { Icon(type.icon(), contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }
        }
    }
}

/** Tests grouped by day; each day is one segmented list. */
private fun LazyListScope.records(records: List<SpeedTestRecord>, unit: SpeedUnit, onOpen: (SpeedTestRecord) -> Unit, onDelete: (SpeedTestRecord) -> Unit) {
    val page = Modifier.widthIn(max = PageWidth).padding(horizontal = 16.dp)
    if (records.isEmpty()) {
        item(key = "none") {
            Text(
                stringResource(R.string.history_no_matches),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = page.fillMaxWidth().padding(32.dp),
            )
        }
        return
    }
    val zone = ZoneId.systemDefault()
    records.groupBy { Instant.ofEpochMilli(it.timestampMillis).atZone(zone).toLocalDate() }.forEach { (day, group) ->
        item(key = "day-$day") { SectionTitle(dayLabel(day), Modifier.animateItem().then(page).fillMaxWidth()) }
        items(group.size, key = { group[it].id }) { index ->
            RecordItem(group[index], unit, index, group.size, onOpen, onDelete, Modifier.animateItem().then(page))
        }
    }
}

@Composable
private fun dayLabel(day: LocalDate): String {
    val today = LocalDate.now()
    return when (day) {
        today -> stringResource(R.string.day_today)
        today.minusDays(1) -> stringResource(R.string.day_yesterday)
        else -> remember(day) { day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordItem(
    record: SpeedTestRecord,
    unit: SpeedUnit,
    index: Int,
    count: Int,
    onOpen: (SpeedTestRecord) -> Unit,
    onDelete: (SpeedTestRecord) -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val m = record.measurement
    val time = remember(record.timestampMillis) { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(record.timestampMillis)) }
    val shapes = ListItemDefaults.segmentedShapes(index, count)
    val deleteLabel = stringResource(R.string.action_delete)
    SwipeToDismissBox(
        state = rememberSwipeToDismissBoxState(),
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        onDismiss = { onDelete(record) },
        backgroundContent = {
            Box(Modifier.fillMaxSize().background(colors.errorContainer, shapes.shape).padding(horizontal = 24.dp), contentAlignment = Alignment.CenterEnd) {
                Icon(Icons.Rounded.Delete, contentDescription = null, tint = colors.onErrorContainer)
            }
        },
    ) {
        SegmentedListItem(
            onClick = { onOpen(record) },
            shapes = shapes,
            // Swiping is invisible to screen readers, so offer the same as an action.
            modifier = Modifier.semantics { customActions = listOf(CustomAccessibilityAction(deleteLabel) { onDelete(record); true }) },
            colors = ListItemDefaults.segmentedColors(containerColor = colors.surfaceContainer),
            leadingContent = { ShapeIcon(record.networkType.icon(), colors.primaryContainer, colors.onPrimaryContainer) },
            supportingContent = { Text(m.info?.isp ?: record.networkType.label(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingContent = {
                Column(horizontalAlignment = Alignment.End) {
                    Text(formatSpeed(unit.fromMbps(m.downloadMbps)), style = NumberStyle.copy(fontSize = 26.dp.asText(), lineHeight = 30.dp.asText()), color = colors.onSurface)
                    Text(
                        "↑ ${formatSpeed(unit.fromMbps(m.uploadMbps))} · ${formatMillis(m.pingMs)} ${stringResource(R.string.unit_ms)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            },
        ) { Text(time, style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
private fun EmptyHistory(onBack: () -> Unit, onRunTest: () -> Unit, modifier: Modifier) {
    val stage = Flare.palette.run { stage(upload) }
    SystemBars(stage.back, stage.back)
    Column(modifier.fillMaxSize().background(stage.back).windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp, vertical = 8.dp)) {
        StageButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), stage.shade, stage.front, onClick = onBack)
        Spacer(Modifier.weight(1f))
        Text(
            stringResource(R.string.history_empty_title),
            style = BigStyle.copy(fontSize = 52.dp.asText(), lineHeight = 54.dp.asText()),
            color = stage.front, modifier = Modifier.padding(horizontal = 4.dp),
        )
        Text(
            stringResource(R.string.history_empty_body), style = MaterialTheme.typography.titleMedium, color = stage.front,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 20.dp),
        )
        val height = ButtonDefaults.LargeContainerHeight
        Button(
            onClick = onRunTest,
            shapes = ButtonDefaults.shapesFor(height),
            colors = ButtonDefaults.buttonColors(stage.front, stage.back),
            modifier = Modifier.padding(bottom = 4.dp).widthIn(max = 480.dp).fillMaxWidth().height(height),
        ) { Text(stringResource(R.string.history_empty_action), style = BigStyle.copy(fontSize = 26.dp.asText()), maxLines = 1) }
    }
}
