package dev.flare.speedtest.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TestPlanTest {
    @Test
    fun `mobile networks get the data saver only while the setting is on`() {
        assertEquals(TestPlan.DataSaver, TestPlan.forNetwork(NetworkType.CELLULAR, saveMobileData = true))
        assertEquals(TestPlan.Standard, TestPlan.forNetwork(NetworkType.CELLULAR, saveMobileData = false))
        (NetworkType.entries - NetworkType.CELLULAR).forEach {
            assertEquals(TestPlan.Standard, TestPlan.forNetwork(it, saveMobileData = true))
        }
    }

    @Test
    fun `hints cover the worst case`() {
        assertEquals(600_000_000L, TestPlan.Standard.maxBytes)
        assertEquals(23, TestPlan.Standard.maxSeconds)
        assertEquals(75_000_000L, TestPlan.DataSaver.maxBytes)
        assertEquals(15, TestPlan.DataSaver.maxSeconds)
    }

    @Test
    fun `plans leave room to measure after the warm-up and stay below the request size Cloudflare accepts`() {
        listOf(TestPlan.Standard, TestPlan.DataSaver).forEach { plan ->
            assertTrue(plan.warmUpMillis < plan.minPhaseMillis)
            assertTrue(plan.minPhaseMillis < plan.maxPhaseMillis)
            assertTrue(plan.latencySamples >= TestPlan.MIN_LATENCY_SAMPLES)
            assertTrue(plan.downloadChunkBytes < 100_000_000L)
        }
    }
}
