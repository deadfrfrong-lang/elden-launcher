package dev.elden.launcher.engine

import dev.elden.launcher.settings.FrameGenConfig
import dev.elden.launcher.settings.FrameGenQuality
import dev.elden.present.AdaptivePacer

/**
 * Decides when a linked runtime may schedule an interpolated frame.
 * This class does not synthesize frames; that requires a native runtime backend.
 */
class FrameGenerationEngine {

    private val pacer = AdaptivePacer()

    fun configure(config: FrameGenConfig) {
        pacer.minPresentMs = config.minPresentMs
        pacer.adaptive = config.adaptivePacing
    }

    /**
     * Called each present tick with the measured base frame time (ms).
     * Returns true when pacing permits an interpolated frame this tick.
     */
    fun shouldInsertInterpolatedFrame(baseFrameMs: Float, config: FrameGenConfig): Boolean {
        if (!config.enabled || config.quality == FrameGenQuality.Off) return false
        if (!baseFrameMs.isFinite() || baseFrameMs <= 0f) return false
        if (config.autoDisableOnDrops && baseFrameMs > 40f) return false
        configure(config)
        val targetInterval = baseFrameMs * config.multiplier.coerceIn(2, 4)
        return pacer.nextSlot(targetInterval, baseFrameMs)
    }
}
