package dev.flare.speedtest.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QualityTest {
    @Test
    fun `stability ignores the slow start and needs a curve`() {
        assertEquals(100, Quality.stability(List(5) { it * 10f } + List(35) { 100f }))
        assertTrue(Quality.stability(List(40) { if (it % 2 == 0) 50f else 150f })!! <= 50)
        assertNull(Quality.stability(emptyList()))
    }

    @Test
    fun `transfer times follow from the speed`() {
        assertEquals(8.0, Quality.secondsFor(100_000_000, 100.0)!!, 1e-9)
        assertNull(Quality.secondsFor(1, 0.0))
    }
}
