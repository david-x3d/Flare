package dev.flare.speedtest.data

import dev.flare.speedtest.data.network.CloudflareSpeedTestEngine
import dev.flare.speedtest.domain.SpeedTestError
import dev.flare.speedtest.domain.SpeedTestEvent
import dev.flare.speedtest.domain.SpeedTestException
import dev.flare.speedtest.domain.TestPhase
import dev.flare.speedtest.domain.TestPlan
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class CloudflareSpeedTestEngineTest {

    private lateinit var server: MockWebServer
    private val uploadedBytes = AtomicLong()
    private val downloadRequests = AtomicInteger()

    /** Short phases keep the suite fast; the logic under test is identical to the real plan. */
    private val plan = TestPlan(
        latencySamples = 5,
        latencyBudgetMillis = 3_000,
        downloadConnections = 3,
        uploadConnections = 2,
        boostConnections = 2,
        downloadChunkBytes = 500_000,
        uploadChunkBytes = 500_000,
        warmUpMillis = 100,
        minPhaseMillis = 300,
        maxPhaseMillis = 700,
        maxDownloadBytes = 1_000_000_000,
        maxUploadBytes = 1_000_000_000,
    )

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.url.encodedPath
                return when {
                    path == "/__down" -> {
                        downloadRequests.incrementAndGet()
                        val bytes = request.url.queryParameter("bytes")!!.toInt()
                        MockResponse.Builder().body(Buffer().write(ByteArray(bytes))).build()
                    }

                    path == "/__up" && request.method == "POST" -> {
                        uploadedBytes.addAndGet(request.bodySize)
                        MockResponse.Builder().code(200).build()
                    }

                    else -> MockResponse.Builder().code(404).build()
                }
            }
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun engine() = CloudflareSpeedTestEngine(baseUrl = server.url("/").toString())

    @Test
    fun `full run emits phases in order and a finished measurement`() = runBlocking {
        val events = withTimeout(30_000) { engine().run(plan).toList() }

        val phases = events.filterIsInstance<SpeedTestEvent.PhaseStarted>().map { it.phase }
        assertEquals(listOf(TestPhase.PING, TestPhase.DOWNLOAD, TestPhase.UPLOAD), phases)
        assertEquals(plan.latencySamples, events.filterIsInstance<SpeedTestEvent.LatencySample>().size)

        val finished = events.last() as SpeedTestEvent.Finished
        assertTrue(finished.measurement.pingMs > 0.0)
        assertTrue(finished.measurement.jitterMs >= 0.0)
        assertTrue(finished.measurement.downloadMbps > 0.0)
        assertTrue(finished.measurement.uploadMbps > 0.0)

        val results = events.filterIsInstance<SpeedTestEvent.PhaseResult>()
        assertEquals(listOf(TestPhase.DOWNLOAD, TestPhase.UPLOAD), results.map { it.phase })
    }

    @Test
    fun `latency is measured with a warm-up and zero byte downloads before any payload`() = runBlocking {
        withTimeout(30_000) { engine().run(plan).toList() }
        val downloads = generateSequence { server.takeRequest(100, TimeUnit.MILLISECONDS) }
            .filter { it.url.encodedPath == "/__down" } // the provider lookup runs alongside
            .map { it.url.queryParameter("bytes") }
            .toList()
        assertEquals(List(plan.latencySamples + 1) { "0" }, downloads.take(plan.latencySamples + 1))
        assertTrue(downloads.any { it == plan.downloadChunkBytes.toString() })
    }

    @Test
    fun `upload sends whole chunks and reports the data used`() = runBlocking {
        val finished = withTimeout(30_000) { engine().run(plan).toList() }.last() as SpeedTestEvent.Finished
        assertTrue(uploadedBytes.get() >= plan.uploadChunkBytes)
        assertTrue(finished.measurement.dataBytes > plan.downloadChunkBytes + plan.uploadChunkBytes)
    }

    @Test
    fun `live throughput is reported and kept as a curve`() = runBlocking {
        val events = withTimeout(30_000) { engine().run(plan).toList() }
        val live = events.filterIsInstance<SpeedTestEvent.Throughput>().filter { it.phase == TestPhase.DOWNLOAD }
        assertTrue(live.size > 2)
        assertEquals(1f, live.last().progress, 0f)
        assertEquals(live.map { it.progress }.sorted(), live.map { it.progress })
        val measurement = (events.last() as SpeedTestEvent.Finished).measurement
        assertTrue(measurement.downloadSeries.isNotEmpty())
        assertTrue(measurement.uploadSeries.isNotEmpty())
    }

    @Test
    fun `the data limit ends a phase early`() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val bytes = request.url.queryParameter("bytes")?.toInt() ?: return MockResponse.Builder().code(200).build()
                val builder = MockResponse.Builder().body(Buffer().write(ByteArray(bytes)))
                if (bytes > 0) builder.throttleBody(50_000, 100, TimeUnit.MILLISECONDS)
                return builder.build()
            }
        }
        val limited = plan.copy(downloadConnections = 1, maxPhaseMillis = 20_000, minPhaseMillis = 20_000, maxDownloadBytes = 300_000, maxUploadBytes = 300_000)
        val finished = withTimeout(15_000) { engine().run(limited).toList() }.last() as SpeedTestEvent.Finished
        assertTrue(finished.measurement.downloadMbps in 1.0..10.0)
    }

    @Test
    fun `a fast link does not run past the data limit`() = runBlocking {
        val limited = plan.copy(downloadConnections = 6, uploadConnections = 6, maxDownloadBytes = 3_000_000, maxUploadBytes = 3_000_000)
        val finished = withTimeout(15_000) { engine().run(limited).toList() }.last() as SpeedTestEvent.Finished
        // Every connection may finish the block it is working on, nothing more.
        assertTrue("${finished.measurement.dataBytes}", finished.measurement.dataBytes in 6_000_000..7_000_000)
        assertTrue(finished.measurement.downloadMbps > 0 && finished.measurement.uploadMbps > 0)
    }

    @Test
    fun `being throttled before any data arrives is reported as such`() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                MockResponse.Builder().code(if (request.url.queryParameter("bytes") == "0") 200 else 429).build()
        }
        assertEquals(SpeedTestError.RateLimited, collectError())
    }

    @Test
    fun `being throttled halfway keeps the measurement`() = runBlocking {
        val payloads = AtomicInteger()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val bytes = request.url.queryParameter("bytes")?.toInt() ?: return MockResponse.Builder().code(200).build()
                if (bytes > 0 && payloads.getAndIncrement() >= 6) return MockResponse.Builder().code(429).build()
                val builder = MockResponse.Builder().body(Buffer().write(ByteArray(bytes)))
                if (bytes > 0) builder.throttleBody(100_000, 50, TimeUnit.MILLISECONDS)
                return builder.build()
            }
        }
        val finished = withTimeout(30_000) { engine().run(plan).toList() }.last() as SpeedTestEvent.Finished
        assertTrue(finished.measurement.downloadMbps > 0.0)
    }

    @Test
    fun `server processing time is not part of the ping`() {
        assertEquals(12.0, CloudflareSpeedTestEngine.networkMillis(20.0, "cfRequestDuration;dur=8.0"), 1e-9)
        assertEquals(20.0, CloudflareSpeedTestEngine.networkMillis(20.0, "cfRequestDuration;dur=25"), 1e-9)
        assertEquals(20.0, CloudflareSpeedTestEngine.networkMillis(20.0, null), 1e-9)
    }

    @Test
    fun `unexpected status code becomes EndpointChanged`() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = MockResponse.Builder().code(404).build()
        }
        val error = collectError()
        assertTrue(error is SpeedTestError.EndpointChanged)
        assertEquals(404, (error as SpeedTestError.EndpointChanged).httpCode)
    }

    @Test
    fun `wrong payload size becomes EndpointChanged`() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val asked = request.url.queryParameter("bytes")!!.toInt()
                return MockResponse.Builder().body(Buffer().write(ByteArray(if (asked == 0) 0 else asked / 2))).build()
            }
        }
        val error = collectError()
        assertTrue("was $error", error is SpeedTestError.EndpointChanged)
    }

    @Test
    fun `a connection dropped mid-transfer is replaced instead of failing the test`() = runBlocking {
        val dropped = AtomicInteger()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val bytes = request.url.queryParameter("bytes")?.toInt() ?: return MockResponse.Builder().code(200).build()
                val builder = MockResponse.Builder().body(Buffer().write(ByteArray(bytes)))
                // Cut the very first large download, like a mobile link that corrupts a TLS record.
                if (bytes > 0 && dropped.getAndIncrement() == 0) builder.onResponseBody(SocketEffect.CloseSocket())
                return builder.build()
            }
        }
        val events = engine().run(plan).toList()
        assertTrue(events.last() is SpeedTestEvent.Finished)
    }

    @Test
    fun `a failed latency probe is retried`() = runBlocking {
        val probes = AtomicInteger()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val bytes = request.url.queryParameter("bytes")?.toInt() ?: return MockResponse.Builder().code(200).build()
                if (bytes == 0 && probes.getAndIncrement() == 2) {
                    return MockResponse.Builder().onRequestStart(SocketEffect.CloseSocket()).build()
                }
                return MockResponse.Builder().body(Buffer().write(ByteArray(bytes))).build()
            }
        }
        val events = engine().run(plan).toList()
        assertTrue(events.last() is SpeedTestEvent.Finished)
    }

    @Test
    fun `persistent transfer failures still end in an error`() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val bytes = request.url.queryParameter("bytes")?.toInt() ?: return MockResponse.Builder().code(200).build()
                val builder = MockResponse.Builder().body(Buffer().write(ByteArray(bytes)))
                if (bytes > 0) builder.onResponseBody(SocketEffect.CloseSocket())
                return builder.build()
            }
        }
        val error = collectError()
        assertTrue("was $error", error !is SpeedTestError.EndpointChanged)
    }

    @Test
    fun `unreachable server becomes Unreachable`() = runBlocking {
        val url = server.url("/").toString()
        server.close()
        val error = collectError(CloudflareSpeedTestEngine(baseUrl = url))
        assertTrue("was $error", error is SpeedTestError.Unreachable)
    }

    @Test
    fun `cancelling the collector aborts in-flight transfers promptly`() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val bytes = request.url.queryParameter("bytes")?.toInt() ?: 0
                return MockResponse.Builder()
                    .body(Buffer().write(ByteArray(bytes)))
                    .throttleBody(50_000, 1, TimeUnit.SECONDS) // would take ~40 s for 2 MB
                    .build()
            }
        }
        val slow = plan.copy(downloadChunkBytes = 2_000_000, minPhaseMillis = 60_000, maxPhaseMillis = 60_000)
        val job = async(Dispatchers.Default) { engine().run(slow).toList() }
        delay(1_500)
        val started = System.nanoTime()
        job.cancel()
        runCatching { job.await() }
        val tookMillis = (System.nanoTime() - started) / 1_000_000
        assertTrue("cancellation took ${tookMillis}ms", tookMillis < 3_000)
    }

    @Test
    fun `time limit ends a slow transfer with a result instead of hanging`() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val bytes = request.url.queryParameter("bytes")?.toInt() ?: 0
                val builder = MockResponse.Builder().body(Buffer().write(ByteArray(bytes)))
                if (bytes > 0) builder.throttleBody(100_000, 1, TimeUnit.SECONDS)
                return builder.build()
            }
        }
        val tight = plan.copy(downloadChunkBytes = 3_000_000, maxPhaseMillis = 1_500)
        val events = withTimeout(30_000) { engine().run(tight).toList() }
        val download = events.filterIsInstance<SpeedTestEvent.PhaseResult>().first { it.phase == TestPhase.DOWNLOAD }
        assertTrue(download.mbps > 0.0)
    }

    private suspend fun collectError(engine: CloudflareSpeedTestEngine = engine()): SpeedTestError {
        try {
            withTimeout(30_000) { engine.run(plan).toList() }
        } catch (e: SpeedTestException) {
            return e.error
        }
        fail("expected a SpeedTestException")
        throw AssertionError()
    }
}
