package dev.flare.speedtest.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.SpeedTestRecord
import dev.flare.speedtest.domain.SpeedUnit
import dev.flare.speedtest.domain.transferCsv
import dev.flare.speedtest.ui.components.rememberCsvExport
import dev.flare.speedtest.ui.test.ResultDetails
import dev.flare.speedtest.ui.test.ResultHeadline
import dev.flare.speedtest.ui.test.rememberShare
import java.text.DateFormat
import java.util.Date

/** Everything about one saved test in a bottom sheet, with share and delete. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordSheet(record: SpeedTestRecord, unit: SpeedUnit, onDismiss: () -> Unit, onDelete: (SpeedTestRecord) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        RecordContent(record, unit, onDelete)
    }
}

@Composable
internal fun RecordContent(record: SpeedTestRecord, unit: SpeedUnit, onDelete: (SpeedTestRecord) -> Unit) {
    val m = record.measurement
    val share = rememberShare(m, unit)
    val exportCsv = rememberCsvExport()
    val date = remember(record) { DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT).format(Date(record.timestampMillis)) }
    val colors = MaterialTheme.colorScheme
    val height = ButtonDefaults.MediumContainerHeight

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(date, style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
        ResultHeadline(m, unit)
        ResultDetails(m, record.networkType, unit)
        if (m.samples.isNotEmpty()) {
            TextButton(onClick = { exportCsv("flare-transfers-${record.timestampMillis}.csv") { transferCsv(m.samples) } }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.export_transfers), modifier = Modifier.padding(start = 8.dp))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = share,
                shapes = ButtonDefaults.shapesFor(height),
                contentPadding = ButtonDefaults.contentPaddingFor(height),
                modifier = Modifier.weight(1f).height(height),
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(24.dp))
                Text(stringResource(R.string.action_share), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
            }
            FilledTonalButton(
                onClick = { onDelete(record) },
                shapes = ButtonDefaults.shapesFor(height),
                colors = ButtonDefaults.filledTonalButtonColors(colors.errorContainer, colors.onErrorContainer),
                contentPadding = ButtonDefaults.contentPaddingFor(height),
                modifier = Modifier.weight(1f).height(height),
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(24.dp))
                Text(stringResource(R.string.action_delete), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}
