package dev.elden.launcher.settings

/** Game edition the launcher manages. */
enum class Edition(val displayName: String, val requiresRcpc: Boolean) {
    Switch2("Nintendo Switch 2", requiresRcpc = false),
    Ps4("PlayStation 4", requiresRcpc = true),
}

/** Graphics quality profile. */
enum class GraphicsProfile(
    val id: Int,
    val label: String,
    val resolutionScale: Float,
    val anisotropy: Int,
    val targetFrameMs: Int,
    val description: String,
) {
    Fidelity(0, "Fidelity", 1.00f, 16, 33, "Native res, max texture filtering"),
    Balanced(1, "Balanced", 0.85f, 8, 33, "Slight res scale, good all-round"),
    Performance(2, "Performance", 0.70f, 4, 25, "Resolution scale for smoothness"),
    Battery(3, "Battery", 0.60f, 2, 33, "Lower res + capped 30 FPS for battery"),
}

/** Frame generation quality preset. */
enum class FrameGenQuality(val cost: Float) {
    Off(0f), Quality(0.35f), Balanced(0.55f), Performance(0.75f), Ultra(0.9f)
}

/** Frame-generation scheduling preferences; interpolation requires a runtime backend. */
data class FrameGenConfig(
    val enabled: Boolean = false,
    val multiplier: Int = 2,
    val quality: FrameGenQuality = FrameGenQuality.Balanced,
    val adaptivePacing: Boolean = true,
    val autoDisableOnDrops: Boolean = true,
    val minPresentMs: Int = 12,
)

/**
 * CPU compatibility / performance tuning for broad ARM64 device support.
 *
 * The affinity mask is a Linux CPU-set bitmask; [bigCoreAffinity] restricts the
 * game's critical threads to the big (and mid, when [allowMidCluster]) clusters.
 */
data class CpuTuning(
    val bigCoreAffinity: Long = 0xF0L,
    val midCoreAffinity: Long = 0x0FL,
    val allowMidCluster: Boolean = true,
    val enableSustainedPerf: Boolean = true,
    val maxBigCorePercent: Int = 100,
) {
    fun effectiveMask(): Long = bigCoreAffinity or if (allowMidCluster) midCoreAffinity else 0L
}
