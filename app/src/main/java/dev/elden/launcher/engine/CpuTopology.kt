package dev.elden.launcher.engine

/** Pure helpers for grouping CPU IDs into frequency tiers and creating affinity masks. */
data class CpuCluster(val cpuIds: List<Int>, val maxFreqKHz: Long)

internal object CpuTopology {
    fun clusters(maxFrequencyByCpu: Map<Int, Long>): List<CpuCluster> {
        val groups = maxFrequencyByCpu.entries
            .groupBy({ it.value }, { it.key })
            .toMutableMap()

        if (groups.size > 1 && groups.containsKey(0L)) {
            val unknownCpuIds = groups.remove(0L).orEmpty()
            val lowestKnownFrequency = groups.keys.minOrNull()
            if (lowestKnownFrequency != null) {
                groups[lowestKnownFrequency] = groups.getValue(lowestKnownFrequency) + unknownCpuIds
            } else {
                groups[0L] = unknownCpuIds
            }
        }

        return groups.entries
            .sortedByDescending { it.key }
            .map { (frequency, cpuIds) -> CpuCluster(cpuIds.sorted(), frequency) }
    }

    fun affinityMask(cpuIds: Iterable<Int>): Long = cpuIds
        .filter { it in 0..63 }
        .fold(0L) { mask, cpu -> mask or (1L shl cpu) }
}
