package dev.flare.speedtest.data

import dev.flare.speedtest.data.network.CloudflareSpeedTestEngine
import dev.flare.speedtest.domain.SpeedTestEvent
import dev.flare.speedtest.domain.TestPlan
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** One small test against the real servers. Off by default: set FLARE_LIVE_TEST=1 to run it. */
@RunWith(RobolectricTestRunner::class) // for Android's JSON parser
@Config(sdk = [35])
class LiveSpeedTest {
    @Test
    fun `measures a real connection`() {
        assumeTrue(System.getenv("FLARE_LIVE_TEST") == "1")
        val events = runBlocking { withTimeout(60_000) { CloudflareSpeedTestEngine().run(TestPlan.DataSaver).toList() } }
        val result = (events.last() as SpeedTestEvent.Finished).measurement
        println("LIVE down=${result.downloadMbps} up=${result.uploadMbps} ping=${result.pingMs} jitter=${result.jitterMs} info=${result.info?.serverCode} bytes=${result.dataBytes}")
        assertTrue(result.downloadMbps > 0 && result.uploadMbps > 0 && result.pingMs > 0)
        // Each connection may finish its current block, nothing more.
        assertTrue(result.dataBytes <= TestPlan.DataSaver.maxBytes * 1.05)
    }
}
