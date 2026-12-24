package dev.flare.speedtest.data.network

import dev.flare.speedtest.domain.ConnectionInfo
import dev.flare.speedtest.domain.LiveSpeedMeter
import dev.flare.speedtest.domain.Measurement
import dev.flare.speedtest.domain.SpeedTestEngine
import dev.flare.speedtest.domain.SpeedTestError
import dev.flare.speedtest.domain.SpeedTestEvent
import dev.flare.speedtest.domain.SpeedTestException
import dev.flare.speedtest.domain.Statistics
import dev.flare.speedtest.domain.TestPhase
import dev.flare.speedtest.domain.TestPlan
import dev.flare.speedtest.domain.ThroughputRecorder
import java.io.IOException
import java.util.Collections
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.ConnectionPool
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import okio.BufferedSink
import org.json.JSONObject

/**
 * Speed test against the Cloudflare speed endpoints.
 *
 * - **Latency**: one warm-up request (opens the TLS connection), then up to `latencySamples` times
 *   `GET /__down?bytes=0`, timing the wait for the response headers minus the processing time the
 *   server reports. Ping is the median, jitter the mean difference between neighbouring samples.
 * - **Download / upload**: N parallel HTTP/1.1 connections (really parallel TCP streams, not one
 *   multiplexed HTTP/2 connection) stream without pauses into one byte counter. Fast links get
 *   extra connections during the warm-up. A phase ends when
 *   the speed is stable, or at the time or data limit of the [TestPlan]. [ThroughputRecorder] turns
 *   the counter into the result.
 * - **Latency under load**: pings on a connection of their own while a phase saturates the link.
 */
class CloudflareSpeedTestEngine(
    private val client: OkHttpClient = createHttpClient(),
    baseUrl: String = CloudflareEndpoints.BASE_URL,
) : SpeedTestEngine {

    private val base: HttpUrl = baseUrl.toHttpUrl()

    /** Own pool, so pings under load reuse the warm connection of the latency phase. */
    private val pingClient: OkHttpClient = client.newBuilder().connectionPool(ConnectionPool(1, 1, TimeUnit.MINUTES)).build()

    override fun run(plan: TestPlan): Flow<SpeedTestEvent> = channelFlow {
        try {
            send(SpeedTestEvent.PhaseStarted(TestPhase.PING))
            // Provider and server lookup runs alongside the test and never fails it.
            var info: ConnectionInfo? = null
            val infoJob = launch {
                info = withTimeoutOrNull(INFO_TIMEOUT_MILLIS) { fetchInfo() }
                info?.let { send(SpeedTestEvent.Info(it)) }
            }
            val latency = measureLatency(plan)
            send(SpeedTestEvent.LatencyResult(latency.pingMs, latency.jitterMs))

            val download = transferPhase(TestPhase.DOWNLOAD, plan, plan.downloadConnections, plan.maxDownloadBytes) { counter ->
                downloadOne(plan.downloadChunkBytes, counter)
            }
            // Let the queues along the way drain, or the upload starts with the download's backlog.
            delay(SETTLE_MILLIS)
            val payload = Random.nextBytes(UPLOAD_PAYLOAD_BYTES)
            val upload = transferPhase(TestPhase.UPLOAD, plan, plan.uploadConnections, plan.maxUploadBytes) { counter ->
                uploadOne(plan.uploadChunkBytes, counter, payload)
            }
            infoJob.join()
            send(
                SpeedTestEvent.Finished(
                    Measurement(
                        pingMs = latency.pingMs, jitterMs = latency.jitterMs,
                        downloadMbps = download.mbps, uploadMbps = upload.mbps,
                        downloadLoadedMs = download.loadedMs, uploadLoadedMs = upload.loadedMs,
                        dataBytes = download.bytes + upload.bytes, info = info,
                        downloadSeries = download.series, uploadSeries = upload.series,
                    ),
                ),
            )
        } catch (t: Throwable) {
            throw t.toSpeedTestException(base.host)
        }
    }.flowOn(Dispatchers.IO)

    // ---------------------------------------------------------------- connection info

    /** Provider, public IP and serving colo from the same endpoint the Cloudflare web page uses. */
    private suspend fun fetchInfo(): ConnectionInfo? = try {
        val request = Request.Builder()
            .url(base.newBuilder().addPathSegment(CloudflareEndpoints.META_PATH).build())
            .header("User-Agent", USER_AGENT)
            // /meta answers with an empty object unless the request looks like it comes from the page.
            .header("Referer", "${CloudflareEndpoints.BASE_URL}/")
            .header("Origin", CloudflareEndpoints.BASE_URL)
            .build()
        client.executeCancellable(request, callTimeoutMillis = INFO_TIMEOUT_MILLIS) { response, _ ->
            if (!response.isSuccessful) null else parseInfo(response.body.string())
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun parseInfo(json: String): ConnectionInfo? {
        val o = JSONObject(json)
        fun JSONObject.text(key: String) = optString(key).takeIf { it.isNotBlank() && it != "null" }
        // Older responses carry the colo as a plain code, newer ones as an object.
        val colo = o.optJSONObject("colo")
        val info = ConnectionInfo(
            isp = o.text("asOrganization"),
            asn = o.optInt("asn").takeIf { it > 0 },
            ip = o.text("clientIp"),
            serverCode = colo?.text("iata") ?: o.text("colo"),
            serverCity = colo?.text("city"),
            clientCity = o.text("city"),
            country = o.text("country"),
        )
        return info.takeIf { it.isp != null || it.serverCode != null }
    }

    // ---------------------------------------------------------------- latency

    private class Latency(val pingMs: Double, val jitterMs: Double)

    private suspend fun ProducerScope<SpeedTestEvent>.measureLatency(plan: TestPlan): Latency {
        retrying { probeLatency() } // warm-up: pays for DNS + TCP + TLS so the samples reflect the round trip only
        val samples = ArrayList<Double>(plan.latencySamples)
        val deadline = System.nanoTime() + plan.latencyBudgetMillis * NANOS_PER_MILLI
        while (samples.size < plan.latencySamples) {
            if (samples.size >= TestPlan.MIN_LATENCY_SAMPLES && System.nanoTime() >= deadline) break
            val ms = retrying { probeLatency() }
            samples += ms
            send(SpeedTestEvent.LatencySample(ms, samples.size, plan.latencySamples))
        }
        return Latency(Statistics.median(samples), Statistics.jitter(samples))
    }

    /** Milliseconds until the response headers of a zero-byte download arrive. */
    private suspend fun probeLatency(): Double =
        pingClient.executeCancellable(request(downloadUrl(0)), callTimeoutMillis = LATENCY_TIMEOUT_MILLIS) { response, startNanos ->
            val elapsedMs = (System.nanoTime() - startNanos) / 1e6
            checkSuccess(response)
            networkMillis(elapsedMs, response.header("server-timing"))
        }

    // ---------------------------------------------------------------- transfers

    private class DataLimitReached : IOException("data limit reached")

    /**
     * Counts the bytes of a phase over all connections. Every connection checks the limit with each
     * block: at 1 Gbit/s a look every 100 ms would overshoot it by more than 10 MB.
     */
    private class ByteBudget(private val limit: Long) {
        private val spent = AtomicLong()
        private val spentAt = AtomicLong()

        val bytes: Long get() = spent.get()

        /** When the limit was reached, if it was. */
        val spentAtNanos: Long? get() = spentAt.get().takeIf { it != 0L }

        fun spend(bytes: Int) {
            if (spent.addAndGet(bytes.toLong()) < limit) return
            spentAt.compareAndSet(0L, System.nanoTime())
            throw DataLimitReached()
        }
    }

    private class PhaseOutcome(val mbps: Double, val loadedMs: Double?, val bytes: Long, val series: List<Float>)

    /**
     * Runs [transfer] in a loop on every connection until the phase is over. A dropped connection
     * (common on mobile links) is replaced; the phase only fails when transfers keep failing.
     */
    private suspend fun ProducerScope<SpeedTestEvent>.transferPhase(
        phase: TestPhase,
        plan: TestPlan,
        connections: Int,
        maxBytes: Long,
        transfer: suspend (ByteBudget) -> Unit,
    ): PhaseOutcome = coroutineScope {
        send(SpeedTestEvent.PhaseStarted(phase))
        val counter = ByteBudget(maxBytes)
        val failures = AtomicInteger()
        val lastFailure = AtomicReference<Throwable>()
        val throttled = AtomicBoolean()

        fun worker() =
            launch {
                while (isActive && !throttled.get()) {
                    try {
                        transfer(counter)
                    } catch (_: DataLimitReached) {
                        return@launch
                    } catch (e: SpeedTestException) {
                        // Being throttled halfway is fine, there is already something to report.
                        if (e.error != SpeedTestError.RateLimited || counter.bytes == 0L) throw e
                        throttled.set(true)
                    } catch (e: IOException) {
                        lastFailure.set(e)
                        if (failures.incrementAndGet() > MAX_FAILED_TRANSFERS) return@launch
                        client.connectionPool.evictAll()
                        delay(RETRY_DELAY_MILLIS)
                    }
                }
            }
        // Before the first connection starts: a tiny limit can be used up within a millisecond.
        val waitingSince = System.nanoTime()
        val workers = MutableList(connections) { worker() }
        var boosted = plan.boostConnections == 0
        // Pings while the link is saturated reveal bufferbloat.
        val loaded = Collections.synchronizedList(mutableListOf<Double>())
        val probes = launch {
            delay(LOADED_PROBE_START_DELAY_MILLIS)
            while (isActive) {
                try {
                    val ms = probeLatency()
                    loaded += ms
                    trySend(SpeedTestEvent.LoadedLatency(phase, ms))
                } catch (_: IOException) {
                } catch (_: SpeedTestException) {
                    // Pings under load are a bonus; an odd answer must not end the test.
                }
                delay(LOADED_PROBE_INTERVAL_MILLIS)
            }
        }

        val recorder = ThroughputRecorder(plan.warmUpMillis * NANOS_PER_MILLI)
        val meter = LiveSpeedMeter()
        val series = ArrayList<Float>()
        val maxNanos = plan.maxPhaseMillis * NANOS_PER_MILLI
        var lastEmpty = waitingSince
        try {
            while (true) {
                delay(SAMPLE_INTERVAL_MILLIS)
                // At the limit the data stopped somewhere between two looks; that moment counts.
                val now = counter.spentAtNanos ?: System.nanoTime()
                val bytes = counter.bytes
                if (bytes == 0L) {
                    // The clock starts with the first byte, connecting is not part of the measurement.
                    if (workers.all { it.isCompleted } || now - waitingSince > maxNanos) break
                    lastEmpty = now
                    continue
                }
                if (recorder.elapsedNanos == 0L) recorder.update(lastEmpty, 0)
                recorder.update(now, bytes)
                val live = meter.update(now, bytes)
                series += live.toFloat()
                val elapsed = recorder.elapsedNanos
                if (!boosted && elapsed >= plan.warmUpMillis * NANOS_PER_MILLI / 3) {
                    boosted = true
                    if (live >= TestPlan.BOOST_ABOVE_MBPS) repeat(plan.boostConnections) { workers += worker() }
                }
                val progress = maxOf(elapsed.toFloat() / maxNanos, bytes.toFloat() / maxBytes).coerceIn(0f, 1f)
                // Live values are lossy by design: drop one rather than stall the transfers.
                trySend(SpeedTestEvent.Throughput(phase, live, progress))

                val stable = elapsed >= plan.minPhaseMillis * NANOS_PER_MILLI && recorder.isStable()
                if (stable || elapsed >= maxNanos || bytes >= maxBytes || workers.all { it.isCompleted }) break
            }
        } finally {
            probes.cancelAndJoin()
            workers.forEach { it.cancel() }
            workers.joinAll()
        }

        // A connection that keeps breaking or was throttled right away has no speed worth reporting.
        if (failures.get() > MAX_FAILED_TRANSFERS) lastFailure.get()?.let { throw it }
        if (throttled.get() && recorder.elapsedNanos < plan.warmUpMillis * NANOS_PER_MILLI) {
            throw SpeedTestException(SpeedTestError.RateLimited)
        }
        val result = recorder.resultMbps()
        if (result <= 0.0) throw lastFailure.get() ?: SpeedTestException(SpeedTestError.Timeout)
        send(SpeedTestEvent.Throughput(phase, result, 1f))
        send(SpeedTestEvent.PhaseResult(phase, result))
        PhaseOutcome(result, loaded.toList().takeIf { it.isNotEmpty() }?.let(Statistics::median), counter.bytes, series.thinned())
    }

    private suspend fun downloadOne(bytes: Long, counter: ByteBudget) {
        val url = downloadUrl(bytes)
        client.executeCancellable(request(url)) { response, _ ->
            checkSuccess(response)
            val source = response.body.source()
            val buffer = ByteArray(BUFFER_BYTES)
            var total = 0L
            while (true) {
                val read = source.read(buffer)
                if (read == -1) break
                total += read
                counter.spend(read)
            }
            if (total != bytes) {
                throw SpeedTestException(
                    SpeedTestError.EndpointChanged(url.toString(), response.code, "expected $bytes bytes, received $total"),
                )
            }
        }
    }

    /** Posts [bytes] of random data and waits until the server has acknowledged the whole body. */
    private suspend fun uploadOne(bytes: Long, counter: ByteBudget, payload: ByteArray) {
        val request = Request.Builder().url(uploadUrl()).header("User-Agent", USER_AGENT).post(RandomBody(bytes, payload, counter)).build()
        client.executeCancellable(request) { response, _ -> checkSuccess(response) }
    }

    /** Writes pre-generated random bytes (incompressible, cheap to produce) and counts what it sends. */
    private class RandomBody(
        private val size: Long,
        private val payload: ByteArray,
        private val counter: ByteBudget,
    ) : RequestBody() {
        override fun contentType() = "text/plain".toMediaType()
        override fun contentLength() = size
        override fun isOneShot() = true

        override fun writeTo(sink: BufferedSink) {
            var remaining = size
            var offset = Random.nextInt(payload.size)
            while (remaining > 0) {
                val chunk = minOf(remaining, (payload.size - offset).toLong(), UPLOAD_WRITE_BYTES.toLong()).toInt()
                sink.write(payload, offset, chunk)
                counter.spend(chunk)
                remaining -= chunk
                offset = (offset + chunk) % payload.size
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    /** Runs [block] again on fresh connections when a transient I/O error interrupts it. */
    private suspend fun <T> retrying(block: suspend () -> T): T {
        repeat(MAX_RETRIES) {
            try {
                return block()
            } catch (_: IOException) {
                pingClient.connectionPool.evictAll()
            }
        }
        return block()
    }

    private fun downloadUrl(bytes: Long): HttpUrl = base.newBuilder()
        .addPathSegment(CloudflareEndpoints.DOWNLOAD_PATH)
        .addQueryParameter(CloudflareEndpoints.DOWNLOAD_QUERY_BYTES, bytes.toString())
        .build()

    private fun uploadUrl(): HttpUrl = base.newBuilder().addPathSegment(CloudflareEndpoints.UPLOAD_PATH).build()

    private fun request(url: HttpUrl): Request = Request.Builder()
        .url(url)
        .header("User-Agent", USER_AGENT)
        // No transparent gzip: payload sizes must match the bytes that crossed the wire.
        .header("Accept-Encoding", "identity")
        .build()

    private fun checkSuccess(response: Response) {
        if (response.code == HTTP_TOO_MANY_REQUESTS) throw SpeedTestException(SpeedTestError.RateLimited)
        if (!response.isSuccessful) {
            throw SpeedTestException(SpeedTestError.EndpointChanged(response.request.url.toString(), response.code, null))
        }
    }

    companion object {
        private const val USER_AGENT = "Flare/1.0 (Android speed test)"
        private const val LATENCY_TIMEOUT_MILLIS = 5_000L
        private const val SAMPLE_INTERVAL_MILLIS = 100L
        private const val NANOS_PER_MILLI = 1_000_000L
        private const val HTTP_TOO_MANY_REQUESTS = 429
        private const val BUFFER_BYTES = 64 * 1024
        /** Small enough that even a slow uplink moves the live reading smoothly. */
        private const val UPLOAD_WRITE_BYTES = 16 * 1024
        private const val UPLOAD_PAYLOAD_BYTES = 1024 * 1024
        private const val SETTLE_MILLIS = 400L
        private const val MAX_RETRIES = 2
        private const val MAX_FAILED_TRANSFERS = 8
        private const val RETRY_DELAY_MILLIS = 150L
        private const val MAX_SERIES_POINTS = 60
        private const val INFO_TIMEOUT_MILLIS = 4_000L
        private const val LOADED_PROBE_INTERVAL_MILLIS = 250L
        private const val LOADED_PROBE_START_DELAY_MILLIS = 300L

        private val ServerDuration = Regex("(?:^|[, ])cfRequestDuration;dur=([0-9.]+)")

        /** Takes the processing time the server reports out of a measured wait. */
        internal fun networkMillis(elapsedMs: Double, serverTiming: String?): Double {
            val serverMs = serverTiming?.let { ServerDuration.find(it) }?.groupValues?.get(1)?.toDoubleOrNull() ?: return elapsedMs
            return if (serverMs in 0.0..<elapsedMs) elapsedMs - serverMs else elapsedMs
        }

        /** Evenly picks at most [MAX_SERIES_POINTS] readings. */
        internal fun List<Float>.thinned(): List<Float> =
            if (size <= MAX_SERIES_POINTS) this
            else List(MAX_SERIES_POINTS) { this[it * (size - 1) / (MAX_SERIES_POINTS - 1)] }

        /** HTTP/1.1 on purpose: every request gets its own TCP connection, like a classic speed test. */
        fun createHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectionPool(ConnectionPool(12, 30, TimeUnit.SECONDS))
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()
    }
}
