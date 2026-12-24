package dev.flare.speedtest.domain

/**
 * Records a growing byte counter over one transfer phase and turns it into the phase result.
 *
 * The recording is cut into short slices. Slices from the warm-up are ignored because TCP is still
 * speeding up. Of the rest, the slowest quarter (stalls, reconnects) and the fastest tenth (bursts
 * out of buffers) are dropped and the remainder is averaged, so a single hiccup does not distort
 * the result.
 */
class ThroughputRecorder(
    private val warmUpNanos: Long,
    private val sliceNanos: Long = 250_000_000L,
) {
    private class Slice(val startNanos: Long, val endNanos: Long, val bytes: Long) {
        val mbps get() = Statistics.megabitsPerSecondNanos(bytes, endNanos - startNanos)
    }

    private val slices = ArrayList<Slice>()
    private var startNanos = 0L
    private var sliceStartNanos = 0L
    private var sliceStartBytes = 0L
    private var lastNanos = 0L
    private var lastBytes = 0L
    private var started = false

    val elapsedNanos: Long get() = lastNanos - startNanos

    /** Feeds the counter value observed at [timeNanos]; the first call starts the clock. */
    fun update(timeNanos: Long, totalBytes: Long) {
        if (!started) {
            started = true
            startNanos = timeNanos
            sliceStartNanos = timeNanos
            sliceStartBytes = totalBytes
        } else if (timeNanos - sliceStartNanos >= sliceNanos) {
            slices += Slice(sliceStartNanos, timeNanos, totalBytes - sliceStartBytes)
            sliceStartNanos = timeNanos
            sliceStartBytes = totalBytes
        }
        lastNanos = timeNanos
        lastBytes = totalBytes
    }

    /** Best estimate in Mbit/s from everything recorded so far. */
    fun resultMbps(): Double {
        if (!started) return 0.0
        // A phase that hit its data limit early is short; only skip its first third then.
        val warmUp = minOf(warmUpNanos, elapsedNanos / 3)
        val rates = slices.filter { it.startNanos - startNanos >= warmUp }.map { it.mbps }.sorted()
        if (rates.size < MIN_SLICES) return Statistics.megabitsPerSecondNanos(lastBytes, elapsedNanos)
        val kept = rates.subList((rates.size * DROP_SLOWEST).toInt(), rates.size - (rates.size * DROP_FASTEST).toInt())
        return Statistics.mean(kept)
    }

    /** True once the last two [windowNanos] after the warm-up averaged the same speed within [tolerance]. */
    fun isStable(windowNanos: Long = 1_500_000_000L, tolerance: Double = 0.04): Boolean {
        val end = slices.lastOrNull()?.endNanos ?: return false
        if (end - 2 * windowNanos - startNanos < warmUpNanos) return false
        fun average(from: Long, to: Long): Double {
            val part = slices.filter { it.startNanos >= from && it.endNanos <= to }
            if (part.isEmpty()) return 0.0
            return Statistics.megabitsPerSecondNanos(part.sumOf { it.bytes }, part.last().endNanos - part.first().startNanos)
        }
        val recent = average(end - windowNanos, end)
        val before = average(end - 2 * windowNanos, end - windowNanos)
        if (recent <= 0.0 || before <= 0.0) return false
        return kotlin.math.abs(recent - before) / maxOf(recent, before) <= tolerance
    }

    private companion object {
        const val MIN_SLICES = 4
        const val DROP_SLOWEST = 0.25
        const val DROP_FASTEST = 0.10
    }
}
