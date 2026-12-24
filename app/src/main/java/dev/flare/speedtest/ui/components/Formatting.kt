package dev.flare.speedtest.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.SpeedUnit
import java.util.Locale
import kotlin.math.roundToLong

/** Speeds read best with fewer decimals as they grow: 0.42, 9.87, 42.1, 940. */
fun formatSpeed(value: Double, locale: Locale = Locale.getDefault()): String = when {
    value < 10.0 -> String.format(locale, "%.2f", value)
    value < 100.0 -> String.format(locale, "%.1f", value)
    else -> String.format(locale, "%.0f", value)
}

fun formatMillis(value: Double, locale: Locale = Locale.getDefault()): String =
    if (value < 10.0) String.format(locale, "%.1f", value) else String.format(locale, "%.0f", value)

/** Decimal units, like the payload sizes: 980 kB, 4.8 MB, 48 MB, 1.2 GB, 60 GB. */
fun formatBytes(bytes: Long, locale: Locale = Locale.getDefault()): String = when {
    bytes < 1_000_000 -> String.format(locale, "%.0f kB", bytes / 1e3)
    bytes < 10_000_000 -> String.format(locale, "%.1f MB", bytes / 1e6)
    bytes < 1_000_000_000 -> String.format(locale, "%.0f MB", bytes / 1e6)
    bytes < 10_000_000_000 -> String.format(locale, "%.1f GB", bytes / 1e9)
    else -> String.format(locale, "%.0f GB", bytes / 1e9)
}

@Composable
fun SpeedUnit.label(): String = stringResource(
    when (this) {
        SpeedUnit.MBIT_PER_SECOND -> R.string.unit_mbit
        SpeedUnit.MBYTE_PER_SECOND -> R.string.unit_mbyte
    },
)

/** How long something takes, in the two biggest units: 4 s, 1 min 20 s, 2 h 5 min. */
@Composable
fun formatDuration(seconds: Double): String {
    val s = seconds.roundToLong()
    return when {
        seconds < 1 -> stringResource(R.string.duration_instant)
        s < 60 -> stringResource(R.string.duration_seconds, s)
        s < 3_600 && s % 60 == 0L || s in 600..<3_600 -> stringResource(R.string.duration_minutes, s / 60)
        s < 3_600 -> stringResource(R.string.duration_minutes_seconds, s / 60, s % 60)
        s < 172_800 -> stringResource(R.string.duration_hours_minutes, s / 3_600, s % 3_600 / 60)
        else -> stringResource(R.string.duration_days, s / 86_400)
    }
}
