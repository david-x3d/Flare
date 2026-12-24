package dev.flare.speedtest.ui.test

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.Measurement
import dev.flare.speedtest.domain.SpeedUnit
import dev.flare.speedtest.ui.components.formatMillis
import dev.flare.speedtest.ui.components.formatSpeed
import dev.flare.speedtest.ui.components.label

/** Returns a click handler that opens the system share sheet with a readable summary. */
@Composable
fun rememberShare(measurement: Measurement?, unit: SpeedUnit): () -> Unit {
    val context = LocalContext.current
    if (measurement == null) return {}
    val summary = stringResource(
        R.string.share_text,
        formatSpeed(unit.fromMbps(measurement.downloadMbps)),
        formatSpeed(unit.fromMbps(measurement.uploadMbps)),
        unit.label(),
        formatMillis(measurement.pingMs),
        formatMillis(measurement.jitterMs),
    )
    val info = measurement.info
    val provider = listOfNotNull(info?.isp, info?.serverCity ?: info?.serverCode).joinToString(" · ")
    val text = if (provider.isBlank()) summary else "$summary\n$provider"
    val title = stringResource(R.string.action_share)
    return {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        try {
            context.startActivity(Intent.createChooser(send, title))
        } catch (_: ActivityNotFoundException) {
            // No app can receive text; there is nothing useful to do.
        }
    }
}
