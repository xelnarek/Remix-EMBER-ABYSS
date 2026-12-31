package com.example.ember.gfx

import com.example.ember.model.FpsCap
import com.example.ember.model.GameMode
import com.example.ember.model.QualityPreset

/**
 * Pure Kotlin render-graph policy deciding which GPU passes run for a given frame.
 * Kept free of Android/GLES dependencies so pass-skipping logic is unit-testable on JVM.
 */
data class RenderPassPlan(
    val shadowSize: Int,
    val bloomMips: Int,
    val runChromaticPass: Boolean,
    val effectiveFpsCap: Int
)

/**
 * Reusable mutable container populated each frame by [RenderPassPolicy.computeInto]
 * to guarantee zero allocations inside the render hot loop.
 */
class MutableRenderPassPlan {
    var shadowSize: Int = 0
    var bloomMips: Int = 0
    var runChromaticPass: Boolean = false
    var effectiveFpsCap: Int = 60

    fun toSnapshot(): RenderPassPlan = RenderPassPlan(
        shadowSize = shadowSize,
        bloomMips = bloomMips,
        runChromaticPass = runChromaticPass,
        effectiveFpsCap = effectiveFpsCap
    )
}

object RenderPassPolicy {
    private const val DISTORTION_EPS = 0.005f
    private const val IDLE_SHADOW_CAP = 512
    private const val IDLE_BLOOM_CAP = 2
    private const val IDLE_FPS_CAP = 60

    fun compute(
        mode: GameMode,
        preset: QualityPreset,
        autoResolution: Boolean,
        maxBloomMips: Int,
        chromaticEnabled: Boolean,
        hasActiveDistortion: Boolean,
        userFpsCap: FpsCap
    ): RenderPassPlan {
        val out = MutableRenderPassPlan()
        computeInto(
            out = out,
            mode = mode,
            preset = preset,
            autoResolution = autoResolution,
            maxBloomMips = maxBloomMips,
            chromaticEnabled = chromaticEnabled,
            hasActiveDistortion = hasActiveDistortion,
            userFpsCap = userFpsCap
        )
        return out.toSnapshot()
    }

    fun computeInto(
        out: MutableRenderPassPlan,
        mode: GameMode,
        preset: QualityPreset,
        autoResolution: Boolean,
        maxBloomMips: Int,
        chromaticEnabled: Boolean,
        hasActiveDistortion: Boolean,
        userFpsCap: FpsCap
    ) {
        val isIdleUi = mode == GameMode.MENU || mode == GameMode.OPTIONS || mode == GameMode.CODEX

        out.shadowSize = when {
            mode == GameMode.CODEX -> 0
            preset.shadowSize <= 0 -> 0
            isIdleUi -> minOf(preset.shadowSize, IDLE_SHADOW_CAP)
            else -> preset.shadowSize
        }

        val allowedMaxMips = if (autoResolution) minOf(4, maxBloomMips) else maxBloomMips
        out.bloomMips = when {
            preset.bloomPasses <= 0 || allowedMaxMips <= 0 -> 0
            isIdleUi -> minOf(IDLE_BLOOM_CAP, allowedMaxMips)
            else -> (preset.bloomPasses + 1).coerceIn(2, allowedMaxMips)
        }

        // Skip full-screen HDR chromatic pass when effect is disabled and all distortions are idle,
        // or in idle UI screens where no combat/sanity impulses are active.
        out.runChromaticPass = hasActiveDistortion || (chromaticEnabled && !isIdleUi)

        val requested = userFpsCap.fps
        out.effectiveFpsCap = if (isIdleUi && (requested <= 0 || requested > IDLE_FPS_CAP)) {
            IDLE_FPS_CAP
        } else {
            requested
        }
    }

    fun hasActiveDistortion(
        impactScaled: Float,
        fireScaled: Float,
        fireCaScaled: Float,
        shockwaveDistort: Float,
        chromaticAberration: Float,
        criticalHealthIntensity: Float,
        heavyDamageDistort: Float,
        speedPulse: Float,
        perfectDashFlash: Float,
        madnessIntensity: Float,
        phantomPulse: Float
    ): Boolean {
        return impactScaled >= DISTORTION_EPS ||
            fireScaled >= DISTORTION_EPS ||
            fireCaScaled >= DISTORTION_EPS ||
            shockwaveDistort >= DISTORTION_EPS ||
            chromaticAberration >= DISTORTION_EPS ||
            criticalHealthIntensity >= DISTORTION_EPS ||
            heavyDamageDistort >= DISTORTION_EPS ||
            speedPulse >= DISTORTION_EPS ||
            perfectDashFlash >= DISTORTION_EPS ||
            madnessIntensity >= DISTORTION_EPS ||
            phantomPulse >= DISTORTION_EPS
    }

    fun computeEffectiveFpsCap(mode: GameMode, userFpsCap: FpsCap): Int {
        val isIdleUi = mode == GameMode.MENU || mode == GameMode.OPTIONS || mode == GameMode.CODEX
        val requested = userFpsCap.fps
        return if (isIdleUi && (requested <= 0 || requested > IDLE_FPS_CAP)) IDLE_FPS_CAP else requested
    }

    fun isHdrActive(hasFloatBuffer: Boolean, hdrEnabled: Boolean): Boolean =
        hasFloatBuffer && hdrEnabled
}
