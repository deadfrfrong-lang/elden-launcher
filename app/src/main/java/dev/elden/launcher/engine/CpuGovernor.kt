package dev.elden.launcher.engine

import dev.elden.launcher.settings.CpuTuning
import java.io.File

/**
 * CPU topology detector and affinity planner for broad device compatibility.
 *
 * Groups logical CPUs by their reported maximum frequency. Applying the plan
 * requires support from the linked native runtime.
 */
class CpuGovernor {

    fun detectClusters(): List<CpuCluster> {
        val cpus = Runtime.getRuntime().availableProcessors()
        val frequencies = (0 until cpus).associateWith { cpu ->
            readLong("/sys/devices/system/cpu/cpu$cpu/cpufreq/cpuinfo_max_freq") ?: 0L
        }
        return CpuTopology.clusters(frequencies)
            .ifEmpty { listOf(CpuCluster((0 until cpus).toList(), 0L)) }
    }

    /** Build a tuning plan for this device. */
    fun planAuto(): CpuTuning {
        val clusters = detectClusters()
        val bigMask = clusters.firstOrNull()?.let { CpuTopology.affinityMask(it.cpuIds) } ?: 0L
        val midMask = clusters.getOrNull(1)?.let { CpuTopology.affinityMask(it.cpuIds) } ?: 0L
        return CpuTuning(
            bigCoreAffinity = bigMask,
            midCoreAffinity = midMask,
            allowMidCluster = clusters.size > 2,
        )
    }

    private fun readLong(path: String): Long? = runCatching {
        File(path).readText().trim().toLong()
    }.getOrNull()
}
