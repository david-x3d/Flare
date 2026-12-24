package dev.flare.speedtest.domain

import kotlin.math.abs
import kotlin.math.sqrt

/** Pure maths behind the speed test; kept free of Android and networking so it is easy to test. */
object Statistics {

    private const val BITS_PER_BYTE = 8.0
    private const val BITS_PER_MEGABIT = 1_000_000.0

    /** Megabit per second for [bytes] transferred in [seconds]: `bytes * 8 / seconds / 1e6`. */
    fun megabitsPerSecond(bytes: Long, seconds: Double): Double {
        if (bytes <= 0L || seconds <= 0.0) return 0.0
        return bytes * BITS_PER_BYTE / seconds / BITS_PER_MEGABIT
    }

    /** Same as [megabitsPerSecond] for a duration in nanoseconds. */
    fun megabitsPerSecondNanos(bytes: Long, nanos: Long): Double =
        megabitsPerSecond(bytes, nanos / 1e9)

    /** Median; the mean of the two middle values for an even count. Empty input yields 0. */
    fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
    }

    fun mean(values: List<Double>): Double = if (values.isEmpty()) 0.0 else values.sum() / values.size

    /** Mean difference between neighbouring samples: how much the ping jumps from one packet to the next. */
    fun jitter(samples: List<Double>): Double = mean(samples.zipWithNext { a, b -> abs(a - b) })

    /** Spread around the mean as a share of it; 0 is perfectly even. */
    fun relativeDeviation(values: List<Double>): Double {
        val mean = mean(values)
        if (values.size < 2 || mean <= 0.0) return 0.0
        return sqrt(values.sumOf { (it - mean) * (it - mean) } / values.size) / mean
    }
}
