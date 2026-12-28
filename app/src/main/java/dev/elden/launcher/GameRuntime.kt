package dev.elden.launcher

import android.content.Context
import android.view.Surface
import android.view.SurfaceHolder
import dev.elden.launcher.engine.NativeBridge
import dev.elden.launcher.settings.CpuTuning
import dev.elden.launcher.settings.Edition
import dev.elden.launcher.settings.FrameGenConfig
import dev.elden.launcher.settings.GraphicsProfile

/**
 * Bridge from the Compose launcher UI to the underlying native runtimes.
 *
 * The actual Switch 2 (Banana Native) and PS4 (Daedalus) runtimes are built from
 * their upstream sources and linked into the same APK; this bridge resolves the
 * correct runtime for the selected [Edition] and forwards launch + tuning calls.
 */
class GameRuntime(private val context: Context) {

    /** Launch a configured game edition onto [surface]. */
    fun launch(
        edition: Edition,
        gamePath: String,
        surface: Surface,
        profile: GraphicsProfile,
        frameGen: FrameGenConfig,
        cpu: CpuTuning,
    ): LaunchResult {
        val native = NativeBridge
        native.setGraphicsProfile(profile.id)
        native.setResolutionScale(profile.resolutionScale)
        native.setAnisotropy(profile.anisotropy)
        native.configureFrameGeneration(
            enabled = frameGen.enabled,
            multiplier = frameGen.multiplier,
            quality = frameGen.quality.ordinal,
        )
        native.applyCpuTuning(cpu.effectiveMask(), cpu.enableSustainedPerf)
        val code = native.startRuntime(edition.name, gamePath, surface)
        return if (code == 0) LaunchResult.Success else LaunchResult.Failure(code)
    }

    fun stop() {
        NativeBridge.stopRuntime()
    }

    sealed interface LaunchResult {
        data object Success : LaunchResult
        data class Failure(val code: Int) : LaunchResult
    }
}
