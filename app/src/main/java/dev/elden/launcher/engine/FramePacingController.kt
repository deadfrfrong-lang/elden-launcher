package dev.elden.launcher.engine

/**
 * Frame-pacing quality controller.
 *
 * Decides, per tick, whether frame generation should insert an interpolated
 * frame or skip, based on both the pacer drift and a rolling frame-time
 * variance score. High variance means the base cadence is unstable; inserting
 * interpolated frames then amplifies judder, so generation temporarily backs
 * off to the native cadence (and resumes once variance settles).
 */
class FramePacingController(private val engine: FrameGenerationEngine) {

    private val window = FloatArray(24)
    private var windowIdx = 0
    private var filled = 0

    fun onTick(baseFrameMs: Float, config: dev.elden.launcher.settings.FrameGenConfig): Boolean {
        if (!baseFrameMs.isFinite() || baseFrameMs <= 0f) return false
        window[windowIdx] = baseFrameMs
        windowIdx = (windowIdx + 1) % window.size
        if (filled < window.size) filled++

        // Variance gate: only insert when the last N frames were stable.
        if (filled == window.size) {
            val mean = window.average().toFloat()
            val variance = window.fold(0f) { acc, v -> acc + (v - mean) * (v - mean) } / window.size
            val unstable = variance > 9f // ~3ms stddev
            if (unstable && config.adaptivePacing) return false
        }
        return engine.shouldInsertInterpolatedFrame(baseFrameMs, config)
    }
}
