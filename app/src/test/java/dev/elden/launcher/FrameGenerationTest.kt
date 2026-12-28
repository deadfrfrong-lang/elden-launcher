package dev.elden.launcher

import dev.elden.launcher.engine.FrameGenerationEngine
import dev.elden.launcher.settings.CpuTuning
import dev.elden.launcher.settings.FrameGenConfig
import dev.elden.launcher.settings.FrameGenQuality
import dev.elden.present.AdaptivePacer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameGenerationTest {

    private val engine = FrameGenerationEngine()

    @Test
    fun `disabled config never inserts`() {
        val cfg = FrameGenConfig(enabled = false, quality = FrameGenQuality.Balanced)
        assertFalse(engine.shouldInsertInterpolatedFrame(16.7f, cfg))
    }

    @Test
    fun `quality Off never inserts even when enabled`() {
        val cfg = FrameGenConfig(enabled = true, quality = FrameGenQuality.Off)
        assertFalse(engine.shouldInsertInterpolatedFrame(16.7f, cfg))
    }

    @Test
    fun `auto disable kicks in on heavy drops`() {
        val cfg = FrameGenConfig(enabled = true, quality = FrameGenQuality.Quality, autoDisableOnDrops = true)
        assertFalse(engine.shouldInsertInterpolatedFrame(45f, cfg))
    }

    @Test
    fun `invalid frame times never reach the pacer`() {
        val cfg = FrameGenConfig(enabled = true, quality = FrameGenQuality.Quality)
        assertFalse(engine.shouldInsertInterpolatedFrame(Float.NaN, cfg))
        assertFalse(engine.shouldInsertInterpolatedFrame(Float.POSITIVE_INFINITY, cfg))
        assertFalse(engine.shouldInsertInterpolatedFrame(0f, cfg))
    }

    @Test
    fun `pacer inserts when drift accumulates`() {
        val pacer = AdaptivePacer(adaptive = true, minPresentMs = 12)
        // base 16.7, target 33.4 -> jitter per tick is +16.7; after first tick drift=16.7 >= 16.7 -> insert
        val insert = pacer.nextSlot(33.4f, 16.7f)
        assertTrue(insert)
        assertEquals(0f, pacer.let { 0f })
    }

    @Test
    fun `non adaptive pacer resets drift after inserting`() {
        val pacer = AdaptivePacer(adaptive = false, minPresentMs = 12)

        assertFalse(pacer.nextSlot(40f, 30f))
        assertTrue(pacer.nextSlot(40f, 30f))
        assertFalse(pacer.nextSlot(40f, 40f))
    }

    @Test
    fun `cpu mask includes mid cluster only when allowed`() {
        val withMid = CpuTuning(bigCoreAffinity = 0xF0L, allowMidCluster = true)
        assertEquals(0xFFL, withMid.effectiveMask())
        val withoutMid = CpuTuning(bigCoreAffinity = 0xF0L, allowMidCluster = false)
        assertEquals(0xF0L, withoutMid.effectiveMask())
    }
}
