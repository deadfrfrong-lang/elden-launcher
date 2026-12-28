package dev.elden.launcher

import dev.elden.launcher.engine.CpuTopology
import dev.elden.launcher.settings.CpuTuning
import org.junit.Assert.assertEquals
import org.junit.Test

class CpuTopologyTest {

    @Test
    fun `clusters preserve sparse CPU IDs and sort by frequency`() {
        val clusters = CpuTopology.clusters(
            mapOf(0 to 1_800L, 1 to 900L, 2 to 1_800L, 3 to 400L),
        )

        assertEquals(listOf(0, 2), clusters[0].cpuIds)
        assertEquals(1_800L, clusters[0].maxFreqKHz)
        assertEquals(listOf(1), clusters[1].cpuIds)
        assertEquals(listOf(3), clusters[2].cpuIds)
    }

    @Test
    fun `affinity mask ignores CPU IDs outside supported bit range`() {
        assertEquals(0x24L, CpuTopology.affinityMask(listOf(2, 5, 64)))
    }

    @Test
    fun `unknown CPU frequencies fall into the lowest known tier`() {
        val clusters = CpuTopology.clusters(mapOf(0 to 1_800L, 1 to 900L, 2 to 0L))

        assertEquals(listOf(0), clusters[0].cpuIds)
        assertEquals(listOf(1, 2), clusters[1].cpuIds)
    }

    @Test
    fun `effective mask uses the detected middle core IDs`() {
        val tuning = CpuTuning(
            bigCoreAffinity = 0xF0L,
            midCoreAffinity = 0x0CL,
            allowMidCluster = true,
        )

        assertEquals(0xFCL, tuning.effectiveMask())
        assertEquals(0xF0L, tuning.copy(allowMidCluster = false).effectiveMask())
    }
}
