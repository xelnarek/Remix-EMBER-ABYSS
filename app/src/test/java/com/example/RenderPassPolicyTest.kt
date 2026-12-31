package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ember.data.ProfileStore
import com.example.ember.gfx.MutableRenderPassPlan
import com.example.ember.gfx.RenderPassPolicy
import com.example.ember.model.FpsCap
import com.example.ember.model.GameMode
import com.example.ember.model.QualityPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RenderPassPolicyTest {

    @Test
    fun menuAndCodexThrottleShadowsBloomAndFps() {
        val menuPlan = RenderPassPolicy.compute(
            mode = GameMode.MENU,
            preset = QualityPreset.ULTRA,
            autoResolution = false,
            maxBloomMips = 5,
            chromaticEnabled = true,
            hasActiveDistortion = false,
            userFpsCap = FpsCap.FPS_120
        )
        assertTrue("Menu shadow should be capped at 512px", menuPlan.shadowSize <= 512)
        assertEquals(2, menuPlan.bloomMips)
        assertFalse("Idle menu should skip CA pass when distortions are zero", menuPlan.runChromaticPass)
        assertEquals(60, menuPlan.effectiveFpsCap)

        val codexPlan = RenderPassPolicy.compute(
            mode = GameMode.CODEX,
            preset = QualityPreset.ULTRA,
            autoResolution = false,
            maxBloomMips = 5,
            chromaticEnabled = true,
            hasActiveDistortion = false,
            userFpsCap = FpsCap.FPS_120
        )
        assertEquals(0, codexPlan.shadowSize)
        assertEquals(2, codexPlan.bloomMips)
        assertFalse(codexPlan.runChromaticPass)
        assertEquals(60, codexPlan.effectiveFpsCap)
    }

    @Test
    fun activeGameplayUsesFullQualityAndHonorsChromaticToggle() {
        val planCaOn = RenderPassPolicy.compute(
            mode = GameMode.PLAYING,
            preset = QualityPreset.ULTRA,
            autoResolution = false,
            maxBloomMips = 5,
            chromaticEnabled = true,
            hasActiveDistortion = false,
            userFpsCap = FpsCap.FPS_120
        )
        assertEquals(QualityPreset.ULTRA.shadowSize, planCaOn.shadowSize)
        assertEquals((QualityPreset.ULTRA.bloomPasses + 1).coerceIn(2, 5), planCaOn.bloomMips)
        assertTrue(planCaOn.runChromaticPass)
        assertEquals(120, planCaOn.effectiveFpsCap)

        val planCaOffIdle = RenderPassPolicy.compute(
            mode = GameMode.PLAYING,
            preset = QualityPreset.HIGH,
            autoResolution = true,
            maxBloomMips = 5,
            chromaticEnabled = false,
            hasActiveDistortion = false,
            userFpsCap = FpsCap.FPS_60
        )
        assertFalse("CA pass should be skipped when disabled and distortions are zero", planCaOffIdle.runChromaticPass)
        assertEquals(60, planCaOffIdle.effectiveFpsCap)
        assertTrue(planCaOffIdle.bloomMips in 0..4)

        val planCaOffWithMadness = RenderPassPolicy.compute(
            mode = GameMode.PLAYING,
            preset = QualityPreset.HIGH,
            autoResolution = true,
            maxBloomMips = 5,
            chromaticEnabled = false,
            hasActiveDistortion = true,
            userFpsCap = FpsCap.FPS_60
        )
        assertTrue("Active distortion/madness must keep CA pass enabled", planCaOffWithMadness.runChromaticPass)
    }

    @Test
    fun zeroAllocContainerAndDistortionThresholdWork() {
        val out = MutableRenderPassPlan()
        RenderPassPolicy.computeInto(
            out = out,
            mode = GameMode.MENU,
            preset = QualityPreset.HIGH,
            autoResolution = true,
            maxBloomMips = 5,
            chromaticEnabled = false,
            hasActiveDistortion = RenderPassPolicy.hasActiveDistortion(
                impactScaled = 0f,
                fireScaled = 0f,
                fireCaScaled = 0f,
                shockwaveDistort = 0f,
                chromaticAberration = 0f,
                criticalHealthIntensity = 0f,
                heavyDamageDistort = 0f,
                speedPulse = 0f,
                perfectDashFlash = 0f,
                madnessIntensity = 0.004f,
                phantomPulse = 0f
            ),
            userFpsCap = FpsCap.FPS_120
        )
        assertFalse(out.runChromaticPass)

        assertTrue(
            RenderPassPolicy.hasActiveDistortion(
                impactScaled = 0f,
                fireScaled = 0f,
                fireCaScaled = 0f,
                shockwaveDistort = 0f,
                chromaticAberration = 0f,
                criticalHealthIntensity = 0f,
                heavyDamageDistort = 0f,
                speedPulse = 0f,
                perfectDashFlash = 0f,
                madnessIntensity = 0f,
                phantomPulse = 0.12f
            )
        )
        assertTrue(RenderPassPolicy.isHdrActive(hasFloatBuffer = true, hdrEnabled = true))
        assertFalse(RenderPassPolicy.isHdrActive(hasFloatBuffer = false, hdrEnabled = true))
        assertFalse(RenderPassPolicy.isHdrActive(hasFloatBuffer = true, hdrEnabled = false))
    }

    @Test
    fun profileStoreMotionBlurDefaultAndRoundTripAreConsistent() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = ProfileStore(ctx)
        val fresh = store.loadOrDetect(persistIfNew = false)
        assertFalse(fresh.settings.motionBlurEnabled)

        val savedWithBlur = fresh.copy(settings = fresh.settings.copy(motionBlurEnabled = true))
        store.save(savedWithBlur, keepBackup = false)
        val reloadedOn = store.loadOrDetect()
        assertTrue(reloadedOn.settings.motionBlurEnabled)

        val savedWithoutBlur = reloadedOn.copy(settings = reloadedOn.settings.copy(motionBlurEnabled = false))
        store.save(savedWithoutBlur, keepBackup = false)
        val reloadedOff = store.loadOrDetect()
        assertFalse(reloadedOff.settings.motionBlurEnabled)
    }
}
