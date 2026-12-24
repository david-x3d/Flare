package dev.flare.speedtest.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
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
import dev.flare.speedtest.ui.components.FlareCard
import dev.flare.speedtest.ui.components.SectionTitle
import dev.flare.speedtest.ui.components.ShapeIcon
import dev.flare.speedtest.ui.components.formatMillis
import dev.flare.speedtest.ui.components.formatSpeed
import dev.flare.speedtest.ui.components.icon
import dev.flare.speedtest.ui.components.label
import dev.flare.speedtest.ui.components.rememberCsvExport
import dev.flare.speedtest.ui.test.DownloadIcon
import dev.flare.speedtest.ui.test.PingIcon
import dev.flare.speedtest.ui.test.UploadIcon
import dev.flare.speedtest.ui.theme.Flare
import dev.flare.speedtest.ui.theme.NumberStyle
import java.text.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date

enum class Period(val days: Long?) { WEEK(7), MONTH(30), ALL(null) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onDelete: (SpeedTestRecord) -> Unit,
    onClear: () -> Unit,
    twoPane: Boolean,
    modifier: Modifier = Modifier,
    onOpen: (SpeedTestRecord) -> Unit = {},
    onRunTest: () -> Unit = {},
) {
    var confirmClear by remember { mutableStateOf(false) }
    var period by rememberSaveable { mutableStateOf(Period.ALL) }
    var network by rememberSaveable { mutableStateOf<NetworkType?>(null) }
    val types = remember(state.records) { state.records.map { it.networkType }.distinct().sortedBy { it.ordinal } }
    // The filter may outlive the last test of its network type.
    val activeNetwork = network?.takeIf { it in types }
    val visible = remember(state.records, period, activeNetwork) {
        val oldest = period.days?.let { System.currentTimeMillis() - it * 86_400_000L } ?: 0L
        state.records.filter { it.timestampMillis >= oldest && (activeNetwork == null || it.networkType == activeNetwork) }
    }
    val exportCsv = rememberCsvExport()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Column(modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection)) {
        LargeFlexibleTopAppBar(
            title = { Text(stringResource(R.string.history_title)) },
            subtitle = if (visible.isEmpty()) null else {
                { Text(pluralStringResource(R.plurals.tests_count, visible.size, visible.size)) }
            },
            actions = {
                if (state.records.isNotEmpty()) {
                    IconButton(onClick = { exportCsv("flare-results-${LocalDate.now()}.csv") { historyCsv(visible) } }, enabled = visible.isNotEmpty()) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = stringResource(R.string.history_export))
                    }
                    IconButton(onClick = { confirmClear = true }) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = stringResource(R.string.history_clear_all))
                    }
                }
            },
            scrollBehavior = scrollBehavior,
        )

        val padding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp)
        val overview: LazyListScope.() -> Unit = {
            item(key = "filters") { Filters(types, period, { period = it }, activeNetwork, { network = it }) }
            if (visible.isNotEmpty()) {
                item(key = "averages") { Averages(visible, state.unit) }
                item(key = "trend") { TrendCard(visible, state.unit) }
            }
        }
        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.size(64.dp)) }

            state.records.isEmpty() -> EmptyHistory(onRunTest, Modifier.fillMaxSize())

            twoPane -> Row(Modifier.fillMaxSize()) {
                LazyColumn(Modifier.weight(1f), contentPadding = padding, verticalArrangement = Arrangement.spacedBy(12.dp), content = overview)
                LazyColumn(Modifier.weight(1f), contentPadding = padding, verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    records(visible, state.unit, onOpen, onDelete)
                }
            }

            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(Modifier.widthIn(max = 640.dp).fillMaxSize(), contentPadding = padding, verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    item(key = "overview") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Filters(types, period, { period = it }, activeNetwork, { network = it })
                            if (visible.isNotEmpty()) {
                                Averages(visible, state.unit)
                                TrendCard(visible, state.unit)
                            }
                        }
                    }
                    records(visible, state.unit, onOpen, onDelete)
                }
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

@Composable
private fun Filters(
    types: List<NetworkType>,
    period: Period,
    onPeriod: (Period) -> Unit,
    network: NetworkType?,
    onNetwork: (NetworkType?) -> Unit,
) {
    Column {
        ConnectedChoice(
            listOf(
                ChoiceOption(Period.WEEK, stringResource(R.string.period_7d)),
                ChoiceOption(Period.MONTH, stringResource(R.string.period_30d)),
                ChoiceOption(Period.ALL, stringResource(R.string.period_all)),
            ),
            period, onPeriod,
        )
        if (types.size > 1) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = network == null, onClick = { onNetwork(null) }, label = { Text(stringResource(R.string.filter_all)) })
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
}

@Composable
private fun Averages(records: List<SpeedTestRecord>, unit: SpeedUnit) {
    val palette = Flare.palette
    val ms = records.map { it.measurement }
    FlareCard {
        Text(stringResource(R.string.stats_average), style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat(DownloadIcon, stringResource(R.string.metric_download), formatSpeed(unit.fromMbps(ms.map { it.downloadMbps }.average())), unit.label(), palette.download.accent, Modifier.weight(1f))
            Stat(UploadIcon, stringResource(R.string.metric_upload), formatSpeed(unit.fromMbps(ms.map { it.uploadMbps }.average())), unit.label(), palette.upload.accent, Modifier.weight(1f))
            Stat(PingIcon, stringResource(R.string.metric_ping), formatMillis(ms.map { it.pingMs }.average()), stringResource(R.string.unit_ms), palette.latency.accent, Modifier.weight(0.8f))
        }
        Text(
            stringResource(R.string.stats_best, formatSpeed(unit.fromMbps(ms.maxOf { it.downloadMbps })), unit.label()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Stat(icon: ImageVector, label: String, value: String, unit: String, color: Color, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
        }
        Text(value, style = MaterialTheme.typography.headlineSmall.merge(NumberStyle), maxLines = 1)
        Text(unit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Tests grouped by day; each day is one segmented list. */
private fun LazyListScope.records(
    records: List<SpeedTestRecord>,
    unit: SpeedUnit,
    onOpen: (SpeedTestRecord) -> Unit,
    onDelete: (SpeedTestRecord) -> Unit,
) {
    if (records.isEmpty()) {
        item(key = "none") {
            Text(
                stringResource(R.string.history_no_matches),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(32.dp),
            )
        }
        return
    }
    val zone = ZoneId.systemDefault()
    records.groupBy { Instant.ofEpochMilli(it.timestampMillis).atZone(zone).toLocalDate() }.forEach { (day, group) ->
        item(key = "day-$day") { SectionTitle(dayLabel(day), Modifier.animateItem()) }
        items(group.size, key = { group[it].id }) { index ->
            RecordItem(group[index], unit, index, group.size, onOpen, onDelete, Modifier.animateItem())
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
    val palette = Flare.palette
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
            leadingContent = { ShapeIcon(record.networkType.icon(), colors.secondaryContainer, colors.onSecondaryContainer) },
            supportingContent = { Text(m.info?.isp ?: record.networkType.label(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingContent = {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Speed(DownloadIcon, palette.download.accent, formatSpeed(unit.fromMbps(m.downloadMbps)))
                        Speed(UploadIcon, palette.upload.accent, formatSpeed(unit.fromMbps(m.uploadMbps)))
                    }
                    Text(
                        "${unit.label()} · ${formatMillis(m.pingMs)} ${stringResource(R.string.unit_ms)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            },
        ) { Text(time, style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
private fun Speed(icon: ImageVector, color: Color, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(value, style = MaterialTheme.typography.titleMedium.merge(NumberStyle), color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun EmptyHistory(onRunTest: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val height = ButtonDefaults.MediumContainerHeight
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        ShapeIcon(Icons.AutoMirrored.Rounded.ShowChart, colors.tertiaryContainer, colors.onTertiaryContainer, polygon = MaterialShapes.SoftBurst, size = 144.dp)
        Text(stringResource(R.string.history_empty_title), style = MaterialTheme.typography.headlineMediumEmphasized, textAlign = TextAlign.Center)
        Text(
            stringResource(R.string.history_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 360.dp),
        )
        Button(
            onClick = onRunTest,
            shapes = ButtonDefaults.shapesFor(height),
            contentPadding = ButtonDefaults.contentPaddingFor(height),
            modifier = Modifier.height(height),
        ) {
            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(24.dp))
            Text(stringResource(R.string.history_empty_action), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
        }
    }
}
