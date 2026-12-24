package dev.flare.speedtest.ui

import android.graphics.Bitmap
import dev.flare.speedtest.ui.test.ResultStage
import dev.flare.speedtest.ui.test.ResultAction
import dev.flare.speedtest.domain.ColorTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.Icons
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

    private fun render(name: String, dark: Boolean = false, colors: ColorTheme = ColorTheme.LIME, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            FlareTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT, colorTheme = colors) {
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) { Box { content() } }
            }
        }
        // Let the springs settle; infinite animations keep the clock busy, so advance by hand.
        compose.mainClock.advanceTimeBy(2_500)
        capture(name)
    }

    private fun capture(name: String) {
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val file = File("build/screenshots/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(file.length() > 1_000)
    }

    private fun testScreen(state: TestUiState) = @Composable {
        TestScreen(state, onStart = {}, onStop = {}, onReset = {}, onDismissError = {}, onHistory = {}, onSettings = {})
    }

    private fun result(open: String? = null, m: Measurement = measurement, unit: SpeedUnit = SpeedUnit.MBIT_PER_SECOND) = @Composable {
        val action = ResultAction("Share", Icons.Rounded.Share) {}
        ResultStage(m, NetworkType.WIFI, unit, onClose = {}, primary = action, secondary = action, initiallyOpen = open)
    }

    private fun history(records: List<SpeedTestRecord>) = @Composable {
        HistoryScreen(HistoryUiState(loading = false, records = records), onBack = {}, onOpen = {}, onDelete = {}, onClear = {}, onRunTest = {})
    }

    private fun settings(colors: ColorTheme = ColorTheme.LIME) = @Composable {
        SettingsScreen(AppSettings(colorTheme = colors), {}, {}, {}, {}, {}, {}, {}, {})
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

    @Test fun ready() = render("ready", content = testScreen(idle))

    @Test fun readyDark() = render("ready_dark", dark = true, content = testScreen(idle.copy(networkType = NetworkType.CELLULAR, plan = TestPlan.DataSaver)))

    @Test fun readyError() = render("ready_error", content = testScreen(idle.copy(error = SpeedTestError.EndpointChanged("https://speed.cloudflare.com/__down", 404, null))))

    @Config(sdk = [35], qualifiers = "w891dp-h411dp-land-xhdpi")
    @Test fun readyLandscape() = render("wide_ready", content = testScreen(idle))

    @Config(sdk = [35], qualifiers = "de-w320dp-h568dp-xhdpi", fontScale = 1.5f)
    @Test fun readySmallLargeText() = render("small_ready", content = testScreen(idle))

    @Test fun runningPing() = render("running_ping", content = testScreen(ping))

    @Test fun runningDownload() = render("running_download", content = testScreen(download))

    @Test fun runningDownloadDark() = render("running_download_dark", dark = true, content = testScreen(download))

    @Test fun runningGigabit() = render("running_gigabit", colors = ColorTheme.EMBER, content = testScreen(download.copy(liveMbps = 1284.0)))

    @Test fun runningUpload() = render("running_upload", content = testScreen(upload))

    @Config(sdk = [35], qualifiers = "w891dp-h411dp-land-xhdpi")
    @Test fun runningLandscape() = render("wide_running", content = testScreen(download))

    @Test fun resultStack() = render("result", content = testScreen(done))

    @Test fun resultDark() = render("result_dark", dark = true, colors = ColorTheme.OCEAN, content = testScreen(done))

    @Test fun resultDownload() = render("result_open_download", content = result("DOWNLOAD"))

    @Test fun resultUpload() = render("result_open_upload", content = result("UPLOAD"))

    @Test fun resultPing() = render("result_open_ping", content = result("PING"))

    @Test fun resultFromOlderVersion() = render("result_legacy", content = result(
        "DOWNLOAD", unit = SpeedUnit.MBYTE_PER_SECOND,
        m = TransferSample(0, 0, TestPhase.DOWNLOAD, 100_000, 99, mbps = 30.0, durationMs = 50.0).let { s ->
            Measurement(12.0, 1.0, 1250.0, 0.42, samples = List(3) { s.copy(round = it) })
        },
    ))

    @Config(sdk = [35], qualifiers = "w1100dp-h760dp-mdpi")
    @Test fun resultTablet() = render("wide_result", content = testScreen(done))

    @Config(sdk = [35], qualifiers = "w891dp-h411dp-land-xhdpi")
    @Test fun resultLandscape() = render("wide_result_phone", content = testScreen(done))

    @Config(sdk = [35], qualifiers = "w891dp-h411dp-land-xhdpi")
    @Test fun resultLandscapeOpen() = render("wide_result_open", content = result("PING"))

    @Config(sdk = [35], qualifiers = "de-w320dp-h568dp-xhdpi", fontScale = 1.5f)
    @Test fun resultSmallLargeText() = render("small_result", content = testScreen(done))

    @Config(sdk = [35], qualifiers = "de-w320dp-h568dp-xhdpi", fontScale = 1.5f)
    @Test fun resultSmallOpen() = render("small_result_open", content = result("DOWNLOAD"))

    @Test fun tappingACardPopsItUp() {
        compose.mainClock.autoAdvance = false
        compose.setContent { FlareTheme(ThemeMode.LIGHT) { result()() } }
        compose.mainClock.advanceTimeBy(2_500)
        val frames = listOf(0L, 100L, 200L, 600L, 1_500L)
        compose.onNodeWithText("Upload").performTouchInput { click(topCenter + Offset(0f, 60f)) }
        frames.zipWithNext { a, b -> b - a }.forEachIndexed { i, step ->
            compose.mainClock.advanceTimeBy(step)
            capture("pop_$i")
        }
        compose.onNodeWithText("Peak").assertIsDisplayed()
        compose.onNodeWithContentDescription("Close details").performClick()
        compose.mainClock.advanceTimeBy(2_500)
        compose.onNodeWithText("Peak").assertDoesNotExist()
    }

    /** The numbers of a common 360 dp phone with the widest figures the tiles have to hold. */
    @Config(sdk = [35], qualifiers = "de-w360dp-h780dp-xxhdpi")
    @Test fun phoneDownload() = render("phone_download", content = result("DOWNLOAD", m = measurement.copy(
        downloadMbps = 80.9, downloadLoadedMs = 150.0, downloadSeries = List(60) { 60f + it % 7 * 6.23f },
    )))

    @Config(sdk = [35], qualifiers = "de-w360dp-h780dp-xxhdpi")
    @Test fun phoneGigabit() = render("phone_gigabit", content = result("DOWNLOAD", m = measurement.copy(
        downloadMbps = 1284.0, downloadLoadedMs = 1150.0, downloadSeries = List(60) { 1100f + it % 7 * 60f },
    )))

    @Config(sdk = [35], qualifiers = "de-w360dp-h780dp-xxhdpi")
    @Test fun phonePing() = render("phone_ping", content = result("PING"))

    @Config(sdk = [35], qualifiers = "de-w360dp-h780dp-xxhdpi")
    @Test fun phoneResult() = render("phone_result", content = testScreen(done))

    @Config(sdk = [35], qualifiers = "de-w360dp-h780dp-xxhdpi")
    @Test fun phoneHistory() = render("phone_history", content = history(records().reversed()))

    @Config(sdk = [35], qualifiers = "de-w360dp-h780dp-xxhdpi")
    @Test fun phoneSettings() = render("phone_settings", content = settings())

    @Test fun historyPage() = render("history", content = history(records().reversed()))

    @Test fun historyDark() = render("history_dark", dark = true, colors = ColorTheme.BERRY, content = history(records().reversed()))

    @Test fun historyEmpty() = render("history_empty", content = history(emptyList()))

    @Test fun settingsPage() = render("settings", content = settings())

    @Test fun settingsDark() = render("settings_dark", dark = true, colors = ColorTheme.SUN, content = settings(ColorTheme.SUN))

    @Config(sdk = [35], qualifiers = "de-w320dp-h568dp-xhdpi", fontScale = 1.3f)
    @Test fun settingsSmallGerman() = render("small_settings", colors = ColorTheme.LAVENDER, content = settings(ColorTheme.LAVENDER))
}
