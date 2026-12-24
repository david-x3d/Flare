package dev.flare.speedtest.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThroughputRecorderTest {
    private val ms = 1_000_000L

    /** Feeds one reading every 50 ms; [mbpsAt] gives the link speed at a time in ms. */
    private fun record(durationMs: Int, warmUpMs: Long = 1_000, mbpsAt: (Int) -> Double) =
        ThroughputRecorder(warmUpMs * ms).apply {
            var bytes = 1_000.0
            update(0, bytes.toLong())
            for (t in 50..durationMs step 50) {
                bytes += mbpsAt(t) * 1_000_000 / 8 * 0.05
                update(t * ms, bytes.toLong())
            }
        }

    @Test
    fun `steady link reports its speed`() {
        assertEquals(100.0, record(5_000) { 100.0 }.resultMbps(), 0.5)
    }

    @Test
    fun `slow start does not count`() {
        assertEquals(200.0, record(6_000) { if (it <= 1_000) it / 5.0 else 200.0 }.resultMbps(), 1.0)
    }

    @Test
    fun `a short stall does not drag the result down`() {
        assertEquals(100.0, record(8_000) { if (it in 4_000..4_500) 0.0 else 100.0 }.resultMbps(), 1.0)
    }

    @Test
    fun `a short burst does not push the result up`() {
        assertEquals(100.0, record(8_000) { if (it in 3_000..3_200) 900.0 else 100.0 }.resultMbps(), 1.0)
    }

    @Test
    fun `a very short recording still yields a result`() {
        assertEquals(400.0, record(300) { 400.0 }.resultMbps(), 10.0)
        assertEquals(0.0, ThroughputRecorder(ms).resultMbps(), 0.0)
    }

    @Test
    fun `stable once two windows in a row agree`() {
        assertTrue(record(5_000) { 100.0 }.isStable())
        assertFalse("too early", record(2_500) { 100.0 }.isStable())
        assertFalse("still speeding up", record(5_000) { it / 10.0 }.isStable())
    }
}
