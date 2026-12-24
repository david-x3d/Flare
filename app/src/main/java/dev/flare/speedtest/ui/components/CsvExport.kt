package dev.flare.speedtest.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.flare.speedtest.R
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lets the user pick a location and writes the CSV text there: `export(fileName) { csv }`. */
@Composable
fun rememberCsvExport(): (fileName: String, csv: () -> String) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val done = stringResource(R.string.export_done)
    val failed = stringResource(R.string.export_failed)
    var pending by remember { mutableStateOf<(() -> String)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val csv = pending
        pending = null
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        // The process may have been recreated while the picker was open; then there is nothing to write.
                        val text = csv?.invoke() ?: throw IOException("Nothing to export")
                        val stream = context.contentResolver.openOutputStream(uri) ?: throw IOException("No output stream")
                        stream.bufferedWriter(Charsets.UTF_8).use { it.write(text) }
                        true
                    } catch (_: IOException) {
                        false
                    } catch (_: SecurityException) {
                        false
                    }
                }
                Toast.makeText(context, if (ok) done else failed, Toast.LENGTH_LONG).show()
            }
        }
    }
    return { fileName, csv ->
        pending = csv
        launcher.launch(fileName)
    }
}
