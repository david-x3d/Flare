package dev.flare.speedtest.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import dev.flare.speedtest.domain.AppSettings
import dev.flare.speedtest.domain.ConnectionInfo
import dev.flare.speedtest.domain.Measurement
import dev.flare.speedtest.domain.NetworkType
import dev.flare.speedtest.domain.SpeedTestError
import dev.flare.speedtest.domain.SpeedTestRecord
import dev.flare.speedtest.domain.SpeedUnit
import dev.flare.speedtest.domain.TestPhase
import dev.flare.speedtest.domain.TestPlan
import dev.flare.speedtest.domain.ThemeMode
import dev.flare.speedtest.domain.TransferSample
import dev.flare.speedtest.ui.history.HistoryScreen
import dev.flare.speedtest.ui.history.HistoryUiState
import dev.flare.speedtest.ui.history.RecordContent
import dev.flare.speedtest.ui.settings.SettingsScreen
import dev.flare.speedtest.ui.test.TestScreen
import dev.flare.speedtest.ui.test.TestUiState
import dev.flare.speedtest.ui.theme.FlareTheme
import java.io.File
import kotlin.math.exp
import kotlin.math.sin
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the real screens headlessly. Guards against composition crashes and, as a side effect,
 * writes screenshots to `build/screenshots` so the layout can be eyeballed without a device.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenSmokeTest {

    @get:Rule
    val compose = createComposeRule()

    private fun series(peak: Double) = List(60) { i ->
        (peak * (1 - exp(-i / 5.0)) * (1 + 0.06 * sin(i * 0.9) + 0.04 * sin(i * 2.3))).toFloat()
    }

    private val measurement = Measurement(
        pingMs = 14.2, jitterMs = 2.1, downloadMbps = 487.3, uploadMbps = 96.4,
        downloadLoadedMs = 38.0, uploadLoadedMs = 71.0, dataBytes = 412_000_000,
        info = ConnectionInfo("Example Telekom", 64500, "2001:db8::17", "FRA", "Frankfurt", "Berlin", "DE"),
        downloadSeries = series(487.3), uploadSeries = series(96.4),
    )

    private fun records() = (1..12).map {
        SpeedTestRecord(
            id = it.toLong(),
            timestampMillis = System.currentTimeMillis() - (13 - it) * 9 * 3_600_000L,
            networkType = if (it % 3 == 0) NetworkType.CELLULAR else NetworkType.WIFI,
            measurement = measurement.copy(downloadMbps = 200.0 + it * 67 % 300, uploadMbps = 40.0 + it * 27 % 80),
        )
    }

    private fun render(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            FlareTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT, dynamicColor = false) {
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) { Box { content() } }
            }
        }
        // Let the springs settle; infinite animations keep the clock busy, so advance by hand.
        compose.mainClock.advanceTimeBy(2_500)
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val file = File("build/screenshots/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(file.length() > 1_000)
    }

    private fun testScreen(state: TestUiState, twoPane: Boolean = false, last: SpeedTestRecord? = null) = @Composable {
        TestScreen(
            state = state, onStart = {}, onStop = {}, onReset = {}, onDismissError = {}, twoPane = twoPane, lastRecord = last,
        )
    }

    private val idle = TestUiState(networkType = NetworkType.WIFI)
    private val ping = TestUiState(phase = TestPhase.PING, progress = 0.06f, livePingMs = 18.4, networkType = NetworkType.WIFI)
    private val download = TestUiState(
        phase = TestPhase.DOWNLOAD, progress = 0.3f, liveMbps = 312.5, pingMs = 14.2, jitterMs = 2.1, livePingMs = 14.2,
        downloadSeries = series(312.5).take(30), networkType = NetworkType.WIFI, info = measurement.info,
    )
    private val upload = download.copy(
        phase = TestPhase.UPLOAD, progress = 0.75f, liveMbps = 88.1, downloadMbps = 487.3,
        downloadSeries = series(487.3), uploadSeries = series(88.0).take(25),
    )
    private val done = upload.copy(
        phase = TestPhase.DONE, progress = 1f, uploadMbps = 96.4, uploadSeries = series(96.4), result = measurement,
    )

    @Test fun testIdle() = render("test_idle", content = testScreen(idle, last = records().last()))

    @Test fun testIdleDark() = render(
        "test_idle_dark", dark = true,
        content = testScreen(idle.copy(networkType = NetworkType.CELLULAR, plan = TestPlan.DataSaver)),
    )

    @Test fun testPing() = render("test_ping", content = testScreen(ping))

    @Test fun testDownload() = render("test_download", content = testScreen(download))

    @Test fun testDownloadDark() = render("test_download_dark", dark = true, content = testScreen(download))

    @Test fun testUpload() = render("test_upload", content = testScreen(upload))

    @Test fun testDone() = render("test_done", content = testScreen(done))

    @Config(sdk = [35], qualifiers = "de-w360dp-h740dp-night-xxhdpi", fontScale = 1.3f)
    @Test fun testDoneGermanLargeText() = render("test_done_de_large", dark = true, content = testScreen(done))

    @Config(sdk = [35], qualifiers = "de-w360dp-h640dp-xxhdpi", fontScale = 1.3f)
    @Test fun testDownloadGermanSmall() = render("test_download_de_small", content = testScreen(download))

    @Test fun testError() = render(
        "test_error",
        content = testScreen(idle.copy(error = SpeedTestError.EndpointChanged("https://speed.cloudflare.com/__down", 404, null))),
    )

    @Config(sdk = [35], qualifiers = "w891dp-h411dp-land-xhdpi")
    @Test fun testDownloadLandscape() = render("test_download_landscape", content = testScreen(download, twoPane = true))

    @Config(sdk = [35], qualifiers = "w891dp-h411dp-land-xhdpi")
    @Test fun testIdleLandscape() = render("test_idle_landscape", content = testScreen(idle, twoPane = true))

    @Config(sdk = [35], qualifiers = "w1100dp-h760dp-mdpi")
    @Test fun testDoneTwoPane() = render("test_done_two_pane", content = testScreen(done, twoPane = true))

    @Test fun history() = render("history", content = {
        HistoryScreen(HistoryUiState(loading = false, records = records().reversed()), onDelete = {}, onClear = {}, twoPane = false)
    })

    @Test fun historyEmpty() = render("history_empty", content = {
        HistoryScreen(HistoryUiState(loading = false), onDelete = {}, onClear = {}, twoPane = false)
    })

    @Test fun record() = render("record", dark = true, content = {
        RecordContent(records().last(), SpeedUnit.MBIT_PER_SECOND, onDelete = {})
    })

    @Test fun recordFromOlderVersion() = render("record_legacy", content = {
        val sample = TransferSample(0, 0, TestPhase.DOWNLOAD, 100_000, 99, mbps = 30.0, durationMs = 50.0)
        val old = Measurement(12.0, 1.0, 250.0, 40.0, samples = List(3) { sample.copy(round = it) })
        RecordContent(records().last().copy(measurement = old), SpeedUnit.MBYTE_PER_SECOND, onDelete = {})
    })

    @Test fun settings() = render("settings", dark = true, content = {
        SettingsScreen(AppSettings(), {}, {}, {}, {}, {}, {}, {})
    })

    @Config(sdk = [35], qualifiers = "de-w360dp-h740dp-xxhdpi")
    @Test fun settingsGerman() = render("settings_de", content = {
        SettingsScreen(AppSettings(), {}, {}, {}, {}, {}, {}, {})
    })
}
