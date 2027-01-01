package com.example.ember.gfx

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.ember.game.GameSimulation
import com.example.ember.model.ArenaLayout
import com.example.ember.model.ArenaType
import com.example.ember.model.DamageNumberHud
import com.example.ember.model.EliteAffix
import com.example.ember.model.EnemyKind
import com.example.ember.model.EnemyMarkerHud
import com.example.ember.model.GameMode
import com.example.ember.model.HudSnapshot
import com.example.ember.model.ObstacleKind
import com.example.ember.model.QualityPreset
import com.example.ember.model.bossIntroSpec
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.tan

class EmberRenderer(
    private val sim: GameSimulation,
    private val onSnapshot: (HudSnapshot) -> Unit
) : EmberRenderHostCallback {

    private var meshes: MeshLibrary? = null
    private var textures: PbrTextureSet? = null
    private var bakedTexSize = 0

    // Programs
    private var progShadow: GlProgram? = null
    private var progSky: GlProgram? = null
    private var progFloor: GlProgram? = null
    private var progArena: GlProgram? = null
    private var progEnemy: GlProgram? = null
    private var progWeapon: GlProgram? = null
    private var progEmissive: GlProgram? = null
    private var progShaft: GlProgram? = null
    private var progBloomDown: GlProgram? = null
    private var progBloomUp: GlProgram? = null
    private var progChromatic: GlProgram? = null
    private var progComposite: GlProgram? = null

    // Render Graph FBOs (Scene HDR -> Dual-Kawase Bloom Pyramid -> HDR Chromatic Impact -> Screen)
    private var sceneFbo = 0
    private var sceneColorTex = 0
    private var sceneDepthRbo = 0
    private var caFbo = 0
    private var caTex = 0
    private val maxBloomMips = 5
    private val bloomDownFbos = IntArray(maxBloomMips)
    private val bloomDownTexs = IntArray(maxBloomMips)
    private val bloomUpFbos = IntArray(maxBloomMips - 1)
    private val bloomUpTexs = IntArray(maxBloomMips - 1)
    private val bloomMipW = IntArray(maxBloomMips)
    private val bloomMipH = IntArray(maxBloomMips)
    private var shadowFbo = 0
    private var shadowTex = 0
    private var activeShadowSize = 0
    private var hasFloatBuffer = false
    private var prevCamYaw = 0f
    private var prevCamPitch = 0f

    private var screenW = 1280
    private var screenH = 720
    private var renderW = 1280
    private var renderH = 720
    private var currentPreset = QualityPreset.HIGH
    private var currentAutoRes = true
    private var dynamicResScale = 1.0f
    private var appliedResScale = 1.0f
    private var resCheckTimer = 0f

    // Zero-GC reusable math matrices & arrays
    private val viewM = FloatArray(16)
    private val projM = FloatArray(16)
    private val viewProjM = FloatArray(16)
    private val invViewProjM = FloatArray(16)
    private val modelM = FloatArray(16)
    private val mvpM = FloatArray(16)
    private val lightViewM = FloatArray(16)
    private val lightProjM = FloatArray(16)
    private val lightVP = FloatArray(16)
    private val lightMVP = FloatArray(16)
    private val ripplesFlat = FloatArray(16)
    private val rippleColsFlat = FloatArray(12)
    private val decalsFlat = FloatArray(64)
    private val dynLightPosFlat = FloatArray(12)
    private val dynLightColFlat = FloatArray(12)
    private val zeroDynLightFlat = FloatArray(12)
    private val projVecIn = FloatArray(4)
    private val projVecOut = FloatArray(4)
    private var projOutX = 0f
    private var projOutY = 0f

    // Async procedural texture state
    @Volatile private var pendingRawTextures: RawPbrTextures? = null
    @Volatile private var pendingTexSize = 0
    @Volatile private var bakingInFlight = false
    @Volatile private var targetsDirty = false
    private var bakeScheduled = false
    private var warmupClearFrames = 2
    private var programInitStep = 0
    private val framePlan = MutableRenderPassPlan()

    // Timing & FPS estimation
    private var lastFrameNs = 0L
    private var fpsAccum = 0
    private var fpsTimer = 0f
    private var fpsEstimate = 60

    override fun targetFpsCap(): Int =
        RenderPassPolicy.computeEffectiveFpsCap(sim.mode, sim.settings.fpsCap)

    override fun onContextCreated() {
        val exts = GLES30.glGetString(GLES30.GL_EXTENSIONS) ?: ""
        hasFloatBuffer = exts.contains("EXT_color_buffer_float") || exts.contains("EXT_color_buffer_half_float")

        meshes = MeshLibrary()
        currentPreset = sim.settings.quality
        // Upload instant 4x4 placeholder so Frame 0 completes immediately
        textures = ProceduralTextures.bakePlaceholder()
        bakedTexSize = 0
        bakeScheduled = false
        targetsDirty = true

        // Defer GLSL program compilation across frames for fast responsive startup
        progShadow = null
        progSky = null
        progFloor = null
        progArena = null
        progEnemy = null
        progWeapon = null
        progEmissive = null
        progShaft = null
        progBloomDown = null
        progBloomUp = null
        progChromatic = null
        progComposite = null
        programInitStep = 0

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        warmupClearFrames = 2
        lastFrameNs = System.nanoTime()
    }

    override fun onViewportChanged(width: Int, height: Int) {
        screenW = width.coerceAtLeast(1)
        screenH = height.coerceAtLeast(1)
        targetsDirty = true
        if (programInitStep < 12) {
            warmupClearFrames = max(warmupClearFrames, 1)
        }
    }

    override fun onRenderFrame() {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = nowNs

        // Guarantee initial frames clear cleanly while EGL finishes settling
        if (warmupClearFrames > 0) {
            warmupClearFrames--
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, screenW, screenH)
            GLES30.glClearColor(0.027f, 0.024f, 0.039f, 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
            return
        }

        if (targetsDirty) {
            targetsDirty = false
            rebuildRenderTargets()
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, screenW, screenH)
            GLES30.glClearColor(0.027f, 0.024f, 0.039f, 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
            return
        }

        // Incrementally compile 1 GLSL program or 3 procedural meshes per frame so GLThread stays responsive
        val meshesPending = meshes?.isReady == false
        if (programInitStep < 12 || meshesPending) {
            if (programInitStep < 12) {
                compileNextPrograms(1)
            } else if (meshesPending) {
                meshes?.initNextBatch(3)
            }
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, screenW, screenH)
            GLES30.glClearColor(0.027f, 0.024f, 0.039f, 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
            return
        }

        if (!bakeScheduled) {
            bakeScheduled = true
            scheduleTextureBake(currentPreset.textureSize)
        }

        // Apply async baked PBR textures once ready (single fast GL upload)
        val readyRaw = pendingRawTextures
        if (readyRaw != null) {
            pendingRawTextures = null
            textures?.release()
            textures = ProceduralTextures.upload(readyRaw, currentPreset.anisoTarget)
            bakedTexSize = pendingTexSize
        }

        // Check dynamic quality/resolution changes
        val s = sim.settings
        if (s.quality != currentPreset || s.autoResolution != currentAutoRes) {
            currentPreset = s.quality
            currentAutoRes = s.autoResolution
            dynamicResScale = 1.0f
            resCheckTimer = 0f
            rebuildRenderTargets()
            if (bakedTexSize != currentPreset.textureSize) {
                scheduleTextureBake(currentPreset.textureSize)
            }
        }

        // Fixed-timestep simulation update
        sim.step(dt)

        fpsAccum++
        fpsTimer += dt
        if (fpsTimer >= 0.5f) {
            fpsEstimate = (fpsAccum / fpsTimer).toInt().coerceIn(1, 240)
            fpsAccum = 0
            fpsTimer = 0f
        }
        resCheckTimer += dt
        if (currentAutoRes && resCheckTimer >= 2.0f) {
            resCheckTimer = 0f
            if (fpsEstimate < 42) {
                dynamicResScale = (dynamicResScale - 0.10f).coerceAtLeast(0.68f)
            } else if (fpsEstimate > 55 && dynamicResScale < 1.0f) {
                dynamicResScale = (dynamicResScale + 0.08f).coerceAtMost(1.0f)
            }
            if (abs(dynamicResScale - appliedResScale) >= 0.07f) {
                rebuildRenderTargets()
            }
        }

        // Distinct Act I / II / III blood-horror lighting & fog palettes
        val arc = sim.atmosphereArc
        val actTheme = when {
            sim.stageEndless -> 1f
            sim.mode == GameMode.MENU -> (sim.settings.effectiveStage().actNumber - 1).coerceIn(0, 2).toFloat()
            else -> (sim.activeStage.actNumber - 1).coerceIn(0, 2).toFloat()
        }
        val fogMul = (0.55f + sim.settings.fogDensity * 0.85f).coerceIn(0.45f, 1.55f)
        val actLightR = when (actTheme.toInt()) { 1 -> 1.08f; 2 -> 0.74f; else -> 0.72f }
        val actLightG = when (actTheme.toInt()) { 1 -> 0.66f; 2 -> 0.74f; else -> 0.80f }
        val actLightB = when (actTheme.toInt()) { 1 -> 0.48f; 2 -> 1.04f; else -> 0.90f }
        val lightR = lerp3(actLightR, 0.98f, 1.16f, arc)
        val lightG = lerp3(actLightG, 0.68f, 0.42f, arc)
        val lightB = lerp3(actLightB, 0.62f, 0.44f, arc)
        val actFogR = when (actTheme.toInt()) { 1 -> 0.038f; 2 -> 0.020f; else -> 0.017f }
        val actFogG = when (actTheme.toInt()) { 1 -> 0.018f; 2 -> 0.018f; else -> 0.024f }
        val actFogB = when (actTheme.toInt()) { 1 -> 0.018f; 2 -> 0.044f; else -> 0.034f }
        val fogR = lerp3(actFogR, 0.034f, 0.050f, arc) * fogMul
        val fogG = lerp3(actFogG, 0.021f, 0.018f, arc) * fogMul
        val fogB = lerp3(actFogB, 0.030f, 0.028f, arc) * fogMul
        val isCathedral = sim.settings.arena == ArenaType.CATHEDRAL

        val shakeScale = if (sim.settings.reducedShake) 0.22f else 1f
        val critScale = if (sim.settings.reducedShake) 0.42f else 1f
        val rawImpact = sim.weaponImpactIntensity.coerceIn(0f, 1.4f)
        val rawFire = sim.weaponFirePulse.coerceIn(0f, 1.5f)
        val impactScaled = rawImpact * shakeScale
        val fireScaled = rawFire * shakeScale
        val fireCaScaled = sim.weaponFireAberration.coerceIn(0f, 1.25f) * shakeScale
        val hasDistortion = RenderPassPolicy.hasActiveDistortion(
            impactScaled = impactScaled,
            fireScaled = fireScaled,
            fireCaScaled = fireCaScaled,
            shockwaveDistort = sim.shockwaveDistort * shakeScale,
            chromaticAberration = sim.chromaticAberration * shakeScale,
            criticalHealthIntensity = sim.criticalHealthIntensity * critScale,
            heavyDamageDistort = sim.heavyDamageDistort * shakeScale,
            speedPulse = sim.speedPulse * shakeScale,
            perfectDashFlash = sim.perfectDashFlash,
            madnessIntensity = sim.madnessIntensity,
            phantomPulse = sim.phantomPulse
        )
        RenderPassPolicy.computeInto(
            out = framePlan,
            mode = sim.mode,
            preset = currentPreset,
            autoResolution = currentAutoRes,
            maxBloomMips = maxBloomMips,
            chromaticEnabled = sim.settings.chromaticAberrationEnabled,
            hasActiveDistortion = hasDistortion,
            userFpsCap = sim.settings.fpsCap
        )
        if (framePlan.shadowSize != activeShadowSize) {
            ensureShadowTarget(framePlan.shadowSize)
        }

        // PASS 1: Wide 44-unit Shadow Depth Pass covering enlarged arena + cover props
        Matrix.setLookAtM(lightViewM, 0, 22f, 44f, 20f, 0f, 0f, 0f, 0f, 1f, 0f)
        Matrix.orthoM(lightProjM, 0, -45f, 45f, -45f, 45f, 4f, 110f)
        Matrix.multiplyMM(lightVP, 0, lightProjM, 0, lightViewM, 0)

        if (activeShadowSize > 0 && shadowFbo != 0) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
            GLES30.glViewport(0, 0, activeShadowSize, activeShadowSize)
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
            GLES30.glCullFace(GLES30.GL_FRONT)
            renderShadowCasters()
            GLES30.glCullFace(GLES30.GL_BACK)
        }

        // Camera setup (aspect-aware wide FOV so portrait phones & Windows have clear peripheral vision)
        val aspect = screenW.toFloat() / screenH.toFloat()
        if (sim.mode == GameMode.CODEX) {
            val codexFov = if (aspect < 0.85f) 56f else 46f
            Matrix.perspectiveM(projM, 0, codexFov, aspect, 0.15f, 60f)
            Matrix.setLookAtM(viewM, 0, 0f, 1.45f, 5.4f, 0f, 0.7f, 0f, 0f, 1f, 0f)
        } else {
            val fovBoost = (sim.fovDeg - 76f) + if (sim.mode == GameMode.CUTSCENE_BOSS) sim.bossCutsceneFovOffset else 0f
            val vFov = computePerspectiveVerticalFov(
                baseHorizFovDeg = sim.settings.baseFovDeg,
                boostDeg = fovBoost,
                aspect = aspect
            )
            Matrix.perspectiveM(projM, 0, vFov, aspect, 0.12f, 180f)
            Matrix.setIdentityM(viewM, 0)
            if (sim.mode == GameMode.PLAYING) {
                val camRollDeg = -Math.toDegrees((sim.strafeTilt + sim.recoilRollOffset).toDouble()).toFloat()
                Matrix.rotateM(viewM, 0, camRollDeg, 0f, 0f, 1f)
            }
            Matrix.rotateM(viewM, 0, -Math.toDegrees(sim.camPitch.toDouble()).toFloat(), 1f, 0f, 0f)
            Matrix.rotateM(viewM, 0, -Math.toDegrees(sim.camYaw.toDouble()).toFloat(), 0f, 1f, 0f)
            Matrix.translateM(viewM, 0, -sim.camX, -sim.camY, -sim.camZ)
        }
        Matrix.multiplyMM(viewProjM, 0, projM, 0, viewM, 0)
        Matrix.invertM(invViewProjM, 0, viewProjM, 0)

        // PASS 2: Scene HDR Pass
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneFbo)
        GLES30.glViewport(0, 0, renderW, renderH)
        GLES30.glClearColor(fogR, fogG, fogB, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        renderSky(arc, if (isCathedral) 1f else 0f, actTheme)

        if (sim.mode == GameMode.CODEX) {
            renderCodexScene(lightR, lightG, lightB, fogR, fogG, fogB)
        } else {
            populateDynamicLights(isCathedral)
            renderArenaWorld(isCathedral, arc, actTheme.toInt(), lightR, lightG, lightB, fogR, fogG, fogB)
            renderEnemies(lightR, lightG, lightB, fogR, fogG, fogB)
            renderPhantoms()
            renderGemsAndProjectiles()
            renderParticles()
            if (isCathedral) renderCathedralLightShafts(actTheme.toInt())
            if (sim.mode == GameMode.PLAYING || sim.mode == GameMode.PAUSED || sim.mode == GameMode.CHOICE) {
                renderReactiveWeapon(aspect)
            }
        }

        // Weapon barrel muzzle UV in GL screen space (origin bottom-left)
        val muzUvX = if (aspect >= 1f) 0.72f else 0.76f
        val muzUvY = if (aspect >= 1f) 0.24f else 0.28f

        var impUvX = 0.5f
        var impUvY = 0.5f
        if (rawImpact > 0.01f && sim.mode == GameMode.PLAYING) {
            if (projectWorldToScreen(sim.weaponImpactX, sim.weaponImpactY, sim.weaponImpactZ)) {
                impUvX = projOutX.coerceIn(0.10f, 0.90f)
                impUvY = (1f - projOutY).coerceIn(0.10f, 0.90f)
            }
        }

        // PASS 3: Conditional Dual-Kawase Bloom Pyramid
        // (9-tap Karis HDR prefilter -> 5-tap Downsample -> 8-tap Anamorphic Tent Upsample w/ Spectral Drift)
        val bloomMips = framePlan.bloomMips
        val fireBloomEnergy = (rawFire * 0.65f + rawImpact * 0.85f).coerceIn(0f, 1.4f)
        if (bloomMips > 0 && bloomDownFbos[0] != 0 && bloomUpFbos[0] != 0) {
            GLES30.glDisable(GLES30.GL_DEPTH_TEST)
            val down = progBloomDown!!
            down.use()
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glUniform1i(down.loc("uTex"), 0)
            GLES30.glUniform1f(down.loc("uThreshold"), max(1.05f, 1.38f - impactScaled * 0.20f))
            GLES30.glUniform1f(down.loc("uKnee"), 0.38f)
            GLES30.glUniform1f(down.loc("uFireBoost"), fireBloomEnergy * 0.65f)

            for (k in 0 until bloomMips) {
                val srcTex = if (k == 0) sceneColorTex else bloomDownTexs[k - 1]
                val srcW = if (k == 0) renderW else bloomMipW[k - 1]
                val srcH = if (k == 0) renderH else bloomMipH[k - 1]
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomDownFbos[k])
                GLES30.glViewport(0, 0, bloomMipW[k], bloomMipH[k])
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, srcTex)
                GLES30.glUniform2f(down.loc("uTexelSize"), 1f / srcW, 1f / srcH)
                GLES30.glUniform1f(down.loc("uIsFirstPass"), if (k == 0) 1f else 0f)
                meshes?.fullscreenQuad?.draw()
            }

            val up = progBloomUp!!
            up.use()
            GLES30.glUniform1i(up.loc("uLowTex"), 0)
            GLES30.glUniform1i(up.loc("uHighTex"), 1)
            val baseScatter = (0.66f + fireBloomEnergy * 0.14f + sim.bloodEmber * 0.06f).coerceIn(0.55f, 0.90f)
            val anamorphic = (fireBloomEnergy * 0.72f + sim.shockwaveDistort * 0.35f).coerceIn(0f, 1.2f)
            val baseDrift = ((rawImpact * 0.70f + rawFire * 0.45f) * shakeScale).coerceIn(0f, 1.0f)

            for (k in (bloomMips - 2) downTo 0) {
                val lowTex = if (k == bloomMips - 2) bloomDownTexs[k + 1] else bloomUpTexs[k + 1]
                val highTex = bloomDownTexs[k]
                val depthFrac = k.toFloat() / max(1, bloomMips - 2).toFloat()
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomUpFbos[k])
                GLES30.glViewport(0, 0, bloomMipW[k], bloomMipH[k])
                GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, lowTex)
                GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, highTex)
                GLES30.glUniform2f(up.loc("uHalfPixel"), 0.5f / bloomMipW[k + 1], 0.5f / bloomMipH[k + 1])
                GLES30.glUniform1f(up.loc("uScatter"), (baseScatter + depthFrac * 0.06f).coerceIn(0.45f, 0.95f))
                GLES30.glUniform1f(up.loc("uHighWeight"), 0.46f - depthFrac * 0.06f)
                GLES30.glUniform1f(up.loc("uAnamorphic"), anamorphic * (0.45f + 0.55f * depthFrac))
                GLES30.glUniform1f(up.loc("uChromaDrift"), baseDrift * (0.35f + 0.65f * depthFrac))
                meshes?.fullscreenQuad?.draw()
            }
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        }

        // PASS 4: Conditional Linear HDR Dual-Origin Cosmic-Horror Chromatic Aberration & Shockwave Pass
        var finalSceneTex = sceneColorTex
        val caProg = progChromatic
        if (framePlan.runChromaticPass && caProg != null && caFbo != 0) {
            GLES30.glDisable(GLES30.GL_DEPTH_TEST)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, caFbo)
            GLES30.glViewport(0, 0, renderW, renderH)
            caProg.use()
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneColorTex)
            GLES30.glUniform1i(caProg.loc("uScene"), 0)
            GLES30.glUniform2f(caProg.loc("uTexelSize"), 1f / renderW, 1f / renderH)
            GLES30.glUniform2f(caProg.loc("uImpactOrigin"), impUvX, impUvY)
            GLES30.glUniform2f(caProg.loc("uMuzzleOrigin"), muzUvX, muzUvY)
            GLES30.glUniform3f(
                caProg.loc("uImpactColor"),
                sim.weaponImpactColorR,
                sim.weaponImpactColorG,
                sim.weaponImpactColorB
            )
            GLES30.glUniform3f(
                caProg.loc("uFireColor"),
                sim.weaponFireColorR,
                sim.weaponFireColorG,
                sim.weaponFireColorB
            )
            GLES30.glUniform1f(caProg.loc("uWeaponImpact"), impactScaled)
            GLES30.glUniform1f(caProg.loc("uImpactAge"), sim.weaponImpactAge)
            GLES30.glUniform1f(caProg.loc("uWeaponFire"), fireScaled)
            GLES30.glUniform1f(caProg.loc("uFireAberration"), fireCaScaled)
            GLES30.glUniform1f(caProg.loc("uTime"), sim.menuOrbitTime)
            GLES30.glUniform1f(caProg.loc("uShockwave"), sim.shockwaveDistort * shakeScale)
            GLES30.glUniform1f(caProg.loc("uAberration"), sim.chromaticAberration * shakeScale)
            GLES30.glUniform1f(caProg.loc("uCriticalHealth"), sim.criticalHealthIntensity * critScale)
            GLES30.glUniform1f(caProg.loc("uDamageDistort"), sim.heavyDamageDistort * shakeScale)
            GLES30.glUniform1f(caProg.loc("uSpeedPulse"), sim.speedPulse * shakeScale)
            GLES30.glUniform1f(caProg.loc("uPerfectDash"), sim.perfectDashFlash)
            GLES30.glUniform1f(caProg.loc("uChromaticEnabled"), if (sim.settings.chromaticAberrationEnabled) 1f else 0f)
            GLES30.glUniform1f(caProg.loc("uChromaticIntensity"), sim.settings.chromaticIntensity)
            GLES30.glUniform1f(caProg.loc("uSanityMadness"), sim.madnessIntensity)
            GLES30.glUniform1f(caProg.loc("uPhantomPulse"), sim.phantomPulse)
            meshes?.fullscreenQuad?.draw()
            finalSceneTex = caTex
        }

        // PASS 5: Final ACES Filmic Composite (Dual-Kawase Bloom + Anamorphic Halo + FXAA + Vignette + Gamma)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, screenW, screenH)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        val comp = progComposite!!
        comp.use()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, finalSceneTex)
        GLES30.glUniform1i(comp.loc("uScene"), 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (bloomMips > 0) bloomUpTexs[0] else finalSceneTex)
        GLES30.glUniform1i(comp.loc("uBloom"), 1)
        GLES30.glUniform2f(comp.loc("uTexelSize"), 1f / renderW, 1f / renderH)
        GLES30.glUniform2f(comp.loc("uImpactOrigin"), impUvX, impUvY)
        GLES30.glUniform2f(comp.loc("uMuzzleOrigin"), muzUvX, muzUvY)
        GLES30.glUniform3f(
            comp.loc("uImpactColor"),
            sim.weaponImpactColorR,
            sim.weaponImpactColorG,
            sim.weaponImpactColorB
        )
        GLES30.glUniform3f(
            comp.loc("uFireColor"),
            sim.weaponFireColorR,
            sim.weaponFireColorG,
            sim.weaponFireColorB
        )
        GLES30.glUniform1f(
            comp.loc("uBloomStrength"),
            if (bloomMips > 0) 0.18f + sim.bloodEmber * 0.07f + impactScaled * 0.13f + fireScaled * 0.08f else 0f
        )
        GLES30.glUniform1f(comp.loc("uWeaponImpact"), impactScaled)
        GLES30.glUniform1f(comp.loc("uWeaponFire"), fireScaled)
        GLES30.glUniform1f(comp.loc("uHdrEnabled"), if (sim.settings.hdrEnabled) 1f else 0f)
        GLES30.glUniform1f(comp.loc("uTime"), sim.menuOrbitTime)
        GLES30.glUniform1f(comp.loc("uCriticalHealth"), sim.criticalHealthIntensity * critScale)
        GLES30.glUniform1f(comp.loc("uDamageDistort"), sim.heavyDamageDistort * shakeScale)
        GLES30.glUniform1f(comp.loc("uSpeedPulse"), sim.speedPulse * shakeScale)
        GLES30.glUniform1f(comp.loc("uDamageFlash"), sim.damageFlash)
        GLES30.glUniform1f(comp.loc("uPerfectDash"), sim.perfectDashFlash)
        GLES30.glUniform1f(comp.loc("uParryFlash"), sim.parryFlash)
        GLES30.glUniform1f(comp.loc("uFxaa"), if (currentPreset.fxaa) 1f else 0f)
        GLES30.glUniform1f(comp.loc("uGrayscale"), if (sim.settings.grayscaleDebug) 1f else 0f)

        // Post-processing user parameters: Film Grain, Motion Blur, and ACES tonemapping
        var dYaw = sim.camYaw - prevCamYaw
        while (dYaw > Math.PI.toFloat()) dYaw -= (Math.PI * 2.0).toFloat()
        while (dYaw < -Math.PI.toFloat()) dYaw += (Math.PI * 2.0).toFloat()
        val dPitch = sim.camPitch - prevCamPitch
        prevCamYaw = sim.camYaw
        prevCamPitch = sim.camPitch
        val motionVecX = (-dYaw * 0.40f + (sim.vx * 0.002f)).coerceIn(-0.05f, 0.05f)
        val motionVecY = (dPitch * 0.40f + (sim.vy * 0.002f)).coerceIn(-0.05f, 0.05f)

        GLES30.glUniform1f(comp.loc("uFilmGrainEnabled"), if (sim.settings.filmGrainEnabled) 1f else 0f)
        GLES30.glUniform1f(comp.loc("uFilmGrainIntensity"), sim.settings.filmGrainIntensity)
        GLES30.glUniform1f(comp.loc("uMotionBlurEnabled"), if (sim.settings.motionBlurEnabled) 1f else 0f)
        GLES30.glUniform1f(comp.loc("uMotionBlurIntensity"), sim.settings.motionBlurIntensity)
        GLES30.glUniform2f(comp.loc("uMotionVector"), motionVecX, motionVecY)
        GLES30.glUniform1f(comp.loc("uAcesExposure"), sim.settings.acesExposure)
        GLES30.glUniform1f(comp.loc("uAcesContrast"), sim.settings.acesContrast)
        GLES30.glUniform1f(comp.loc("uSanityMadness"), sim.madnessIntensity)
        GLES30.glUniform1f(comp.loc("uPhantomPulse"), sim.phantomPulse)
        GLES30.glUniform1f(comp.loc("uBloodVignette"), sim.bloodVignetteIntensity)
        GLES30.glUniform2f(comp.loc("uDamageBias"), sim.damageHitBiasX, sim.damageHitBiasY)
        meshes?.fullscreenQuad?.draw()
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)

        if (sim.shouldPublishSnapshot()) {
            val dmgNumbers: List<DamageNumberHud>
            val markers: List<EnemyMarkerHud>
            if (sim.mode == GameMode.PLAYING) {
                dmgNumbers = ArrayList(8)
                for (i in 0 until GameSimulation.MAX_DMG_NUMS) {
                    if (!sim.dnActive[i]) continue
                    if (projectWorldToScreen(sim.dnX[i], sim.dnY[i], sim.dnZ[i])) {
                        val alpha = (sim.dnLife[i] / sim.dnMaxLife[i].coerceAtLeast(0.05f)).coerceIn(0f, 1f)
                        dmgNumbers.add(
                            DamageNumberHud(projOutX, projOutY, sim.dnAmount[i], sim.dnCrit[i], alpha)
                        )
                    }
                }
                markers = ArrayList(12)
                val camFwdX = -kotlin.math.sin(sim.camYaw) * kotlin.math.cos(sim.camPitch)
                val camFwdY = kotlin.math.sin(sim.camPitch)
                val camFwdZ = -kotlin.math.cos(sim.camYaw) * kotlin.math.cos(sim.camPitch)
                for (i in 0 until GameSimulation.MAX_ENEMIES) {
                    if (!sim.eActive[i] || sim.eDissolve[i] > 0f) continue
                    val kindObj = EnemyKind.entries.getOrElse(sim.eKind[i]) { EnemyKind.SQUID }
                    val isBoss = kindObj.isBoss
                    val isMiniBoss = kindObj.isMiniBoss
                    val isElite = (sim.eElite[i] != 0) && !isBoss && !isMiniBoss
                    val isHighTier = isBoss || isMiniBoss || isElite
                    val hpRatio = (sim.eHp[i] / max(1f, sim.eMaxHp[i])).coerceIn(0f, 1f)
                    val isDamaged = hpRatio < 0.999f
                    val tgProgress = sim.eTelegraph[i].coerceIn(0f, 1f)
                    val telegraphing = tgProgress > 0.08f

                    // Determine if player is actively aiming near this enemy
                    var isTargeted = false
                    if (isHighTier && !isDamaged) {
                        val vx = sim.eX[i] - sim.camX
                        val vy = sim.eY[i] - sim.camY
                        val vz = sim.eZ[i] - sim.camZ
                        val dist = kotlin.math.sqrt(vx * vx + vy * vy + vz * vz)
                        if (dist > 0.01f && dist < 38f) {
                            val dot = (vx * camFwdX + vy * camFwdY + vz * camFwdZ) / dist
                            val aimCone = if (isBoss) 0.86f else if (isMiniBoss) 0.89f else 0.92f
                            isTargeted = dot >= aimCone
                        }
                    }

                    val showHpBar = isHighTier && (isDamaged || isTargeted)
                    if (!showHpBar && !telegraphing) continue

                    val topOffset = when (kindObj) {
                        EnemyKind.SQUID -> 1.85f
                        EnemyKind.SPIDER -> 1.25f
                        EnemyKind.ORACLE -> 2.15f
                        EnemyKind.CULTIST -> 2.05f
                        EnemyKind.WRAITH -> 1.95f
                        EnemyKind.JUGGERNAUT -> 2.55f
                        EnemyKind.LEECH -> 1.15f
                        EnemyKind.SERAPH -> 2.25f
                        EnemyKind.SENTINEL -> 1.85f
                        EnemyKind.HERALD -> 3.05f
                        EnemyKind.MATRIARCH -> 2.55f
                        EnemyKind.INQUISITOR -> 3.15f
                        EnemyKind.SAPPER -> 1.95f
                        EnemyKind.MORTAR -> 2.15f
                        EnemyKind.RIFTWEAVER -> 2.55f
                        EnemyKind.HARPOONER -> 2.05f
                        EnemyKind.GATEKEEPER -> 4.25f
                        EnemyKind.ARCHON -> 3.95f
                        EnemyKind.CINDER_MITE -> 1.15f
                        EnemyKind.ASH_MARKSMAN -> 2.15f
                        EnemyKind.IRON_PHALANX -> 2.65f
                        EnemyKind.PLAGUE_CENSER -> 2.25f
                        EnemyKind.EXECUTIONER -> 3.35f
                    }
                    if (projectWorldToScreen(sim.eX[i], sim.eY[i] + topOffset, sim.eZ[i])) {
                        val affix = EliteAffix.entries.getOrElse(sim.eElite[i]) { EliteAffix.NONE }
                        val label = when {
                            isBoss -> kindObj.title.uppercase()
                            isMiniBoss -> kindObj.title.uppercase()
                            else -> affix.label
                        }
                        val colHex = when {
                            isBoss -> if (sim.eBossPhase[i] == 2) 0xFFE83340 else 0xFFFFC86B
                            isMiniBoss -> 0xFFFFB703
                            else -> affix.colorHex
                        }
                        markers.add(
                            EnemyMarkerHud(
                                xNorm = projOutX,
                                yNorm = projOutY,
                                hpRatio = hpRatio,
                                isElite = isElite,
                                isMiniBoss = isMiniBoss,
                                isBoss = isBoss,
                                showHpBar = showHpBar,
                                affixOrdinal = affix.ordinal,
                                affixLabel = label,
                                affixColorHex = colHex,
                                telegraphing = telegraphing,
                                telegraphProgress = tgProgress,
                                bossPhase = sim.eBossPhase[i]
                            )
                        )
                    }
                }
            } else {
                dmgNumbers = emptyList()
                markers = emptyList()
            }
            onSnapshot(
                sim.buildSnapshot(
                    fpsEstimate = fpsEstimate,
                    hdrActive = RenderPassPolicy.isHdrActive(hasFloatBuffer, sim.settings.hdrEnabled),
                    damageNumbers = dmgNumbers,
                    enemyMarkers = markers
                )
            )
        }
    }

    private fun projectWorldToScreen(x: Float, y: Float, z: Float): Boolean {
        projVecIn[0] = x
        projVecIn[1] = y
        projVecIn[2] = z
        projVecIn[3] = 1f
        Matrix.multiplyMV(projVecOut, 0, viewProjM, 0, projVecIn, 0)
        val w = projVecOut[3]
        if (w <= 0.1f) return false
        val ndcX = projVecOut[0] / w
        val ndcY = projVecOut[1] / w
        if (ndcX < -1.08f || ndcX > 1.08f || ndcY < -1.08f || ndcY > 1.08f) return false
        projOutX = (ndcX + 1f) * 0.5f
        projOutY = (1f - ndcY) * 0.5f
        return true
    }

    private fun compileNextPrograms(count: Int) {
        repeat(count) {
            when (programInitStep) {
                0 -> progShadow = GlProgram(ShaderSources.SHADOW_VS, ShaderSources.SHADOW_FS)
                1 -> progSky = GlProgram(ShaderSources.SKY_VS, ShaderSources.SKY_FS)
                2 -> progFloor = GlProgram(ShaderSources.FLOOR_VS, ShaderSources.FLOOR_FS)
                3 -> progArena = GlProgram(ShaderSources.ARENA_VS, ShaderSources.ARENA_FS)
                4 -> progEnemy = GlProgram(ShaderSources.ENEMY_VS, ShaderSources.ENEMY_FS)
                5 -> progWeapon = GlProgram(ShaderSources.WEAPON_VS, ShaderSources.WEAPON_FS)
                6 -> progEmissive = GlProgram(ShaderSources.EMISSIVE_VS, ShaderSources.EMISSIVE_FS)
                7 -> progShaft = GlProgram(ShaderSources.SHAFT_VS, ShaderSources.SHAFT_FS)
                8 -> progBloomDown = GlProgram(ShaderSources.QUAD_VS, ShaderSources.BLOOM_DOWNSAMPLE_FS)
                9 -> progBloomUp = GlProgram(ShaderSources.QUAD_VS, ShaderSources.BLOOM_UPSAMPLE_FS)
                10 -> progChromatic = GlProgram(ShaderSources.QUAD_VS, ShaderSources.CHROMATIC_IMPACT_FS)
                11 -> progComposite = GlProgram(ShaderSources.QUAD_VS, ShaderSources.COMPOSITE_ACES_FS)
                else -> return
            }
            programInitStep++
        }
    }

    private fun scheduleTextureBake(targetSize: Int) {
        if (bakingInFlight) return
        bakingInFlight = true
        Thread({
            try {
                val raw = ProceduralTextures.generateCpu(targetSize)
                pendingTexSize = targetSize
                pendingRawTextures = raw
            } finally {
                bakingInFlight = false
            }
        }, "EmberTexBake").apply {
            priority = Thread.MIN_PRIORITY
            isDaemon = true
            start()
        }
    }

    private fun renderSky(arc: Float, isCathedral: Float, actTheme: Float) {
        val sky = progSky ?: return
        GLES30.glDepthMask(false)
        sky.use()
        GLES30.glUniformMatrix4fv(sky.loc("uInvViewProj"), 1, false, invViewProjM, 0)
        GLES30.glUniform1f(sky.loc("uTime"), sim.menuOrbitTime)
        GLES30.glUniform1f(sky.loc("uArc"), arc)
        GLES30.glUniform1f(sky.loc("uIsCathedral"), isCathedral)
        GLES30.glUniform1f(sky.loc("uActTheme"), actTheme)
        meshes?.fullscreenQuad?.draw()
        GLES30.glDepthMask(true)
    }

    private fun renderShadowCasters() {
        val sh = progShadow ?: return
        val lib = meshes ?: return
        sh.use()
        val locMvp = sh.loc("uLightMVP")

        // Enemies cast sharp shadows across the 24-unit basalt platform
        for (i in 0 until GameSimulation.MAX_ENEMIES) {
            if (!sim.eActive[i] || sim.eDissolve[i] > 0.5f) continue
            val kind = sim.eKind[i]
            val sScale = when (kind) {
                EnemyKind.EXECUTIONER.id -> 1.38f
                EnemyKind.IRON_PHALANX.id -> 1.24f
                EnemyKind.PLAGUE_CENSER.id -> 1.12f
                EnemyKind.CINDER_MITE.id -> 0.68f
                else -> 1f
            }
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, sim.eX[i], sim.eY[i], sim.eZ[i])
            Matrix.rotateM(modelM, 0, Math.toDegrees(sim.eYaw[i].toDouble()).toFloat(), 0f, 1f, 0f)
            if (sScale != 1f) Matrix.scaleM(modelM, 0, sScale, sScale, sScale)
            Matrix.multiplyMM(lightMVP, 0, lightVP, 0, modelM, 0)
            GLES30.glUniformMatrix4fv(locMvp, 1, false, lightMVP, 0)
            when (kind) {
                EnemyKind.SQUID.id -> lib.squid.draw()
                EnemyKind.SPIDER.id -> lib.spider.draw()
                EnemyKind.ORACLE.id -> lib.oracle.draw()
                EnemyKind.CULTIST.id -> lib.cultist.draw()
                EnemyKind.WRAITH.id -> lib.wraith.draw()
                EnemyKind.JUGGERNAUT.id -> lib.juggernaut.draw()
                EnemyKind.LEECH.id -> lib.leech.draw()
                EnemyKind.SERAPH.id -> lib.seraph.draw()
                EnemyKind.SENTINEL.id -> lib.sentinel.draw()
                EnemyKind.HERALD.id -> lib.herald.draw()
                EnemyKind.MATRIARCH.id -> lib.matriarch.draw()
                EnemyKind.INQUISITOR.id -> lib.inquisitor.draw()
                EnemyKind.SAPPER.id -> lib.sapper.draw()
                EnemyKind.MORTAR.id -> lib.mortar.draw()
                EnemyKind.RIFTWEAVER.id -> lib.riftweaver.draw()
                EnemyKind.HARPOONER.id -> lib.harpooner.draw()
                EnemyKind.GATEKEEPER.id -> lib.gatekeeper.draw()
                EnemyKind.CINDER_MITE.id -> lib.cinderMite.draw()
                EnemyKind.ASH_MARKSMAN.id -> lib.ashMarksman.draw()
                EnemyKind.IRON_PHALANX.id -> lib.ironPhalanx.draw()
                EnemyKind.PLAGUE_CENSER.id -> lib.plagueCenser.draw()
                EnemyKind.EXECUTIONER.id -> lib.executioner.draw()
                else -> lib.archon.draw()
            }
        }

        // Architectural & ritual props cast real grounded shadows onto the basalt floor
        val isCathedral = sim.settings.arena == ArenaType.CATHEDRAL
        if (isCathedral) {
            for (i in 0 until 8) {
                val a = (i / 8f) * 6.28318f
                Matrix.setIdentityM(modelM, 0)
                Matrix.translateM(modelM, 0, cos(a) * 41.2f, 0f, sin(a) * 41.2f)
                Matrix.multiplyMM(lightMVP, 0, lightVP, 0, modelM, 0)
                GLES30.glUniformMatrix4fv(locMvp, 1, false, lightMVP, 0)
                lib.column.draw()
            }
        }
        // Tactical cover obstacles cast shadows across the arena zones
        for (obs in ArenaLayout.obstacles) {
            val gy = ArenaLayout.groundHeightAt(obs.x, obs.z)
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, obs.x, gy, obs.z)
            if (!obs.isCircle && obs.halfD > obs.halfW) {
                Matrix.rotateM(modelM, 0, 90f, 0f, 1f, 0f)
            }
            Matrix.multiplyMM(lightMVP, 0, lightVP, 0, modelM, 0)
            GLES30.glUniformMatrix4fv(locMvp, 1, false, lightMVP, 0)
            when (obs.kind) {
                ObstacleKind.PILLAR -> lib.coverPillar.draw()
                ObstacleKind.SARCOPHAGUS -> lib.sarcophagusWall.draw()
                ObstacleKind.IRON_BARRIER -> lib.ironBarrier.draw()
                ObstacleKind.MONOLITH -> lib.monolith.draw()
            }
        }
        // Destructible Ossuary Totems cast shadows
        for (t in 0 until GameSimulation.MAX_TOTEMS) {
            if (!sim.totemActive[t]) continue
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, sim.totemX[t], sim.totemY[t], sim.totemZ[t])
            Matrix.multiplyMM(lightMVP, 0, lightVP, 0, modelM, 0)
            GLES30.glUniformMatrix4fv(locMvp, 1, false, lightMVP, 0)
            lib.ossuaryTotem.draw()
        }
        // Volatile Blood Urns cast grounded shadows
        for (u in 0 until GameSimulation.MAX_URNS) {
            if (!sim.urnActive[u]) continue
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, sim.urnX[u], sim.urnY[u], sim.urnZ[u])
            Matrix.multiplyMM(lightMVP, 0, lightVP, 0, modelM, 0)
            GLES30.glUniformMatrix4fv(locMvp, 1, false, lightMVP, 0)
            lib.reliquaryUrn.draw()
        }
        if (sim.settings.arena == ArenaType.ECLIPSE_ALTAR) {
            for (a in sim.pylonAngles) {
                Matrix.setIdentityM(modelM, 0)
                Matrix.translateM(modelM, 0, cos(a) * sim.pylonRadius, 0f, sin(a) * sim.pylonRadius)
                Matrix.multiplyMM(lightMVP, 0, lightVP, 0, modelM, 0)
                GLES30.glUniformMatrix4fv(locMvp, 1, false, lightMVP, 0)
                lib.pylon.draw()
            }
        }
        if (sim.shrineActive) {
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, sim.shrineX, ArenaLayout.groundHeightAt(sim.shrineX, sim.shrineZ), sim.shrineZ)
            Matrix.rotateM(modelM, 0, sim.menuOrbitTime * 28f, 0f, 1f, 0f)
            Matrix.multiplyMM(lightMVP, 0, lightVP, 0, modelM, 0)
            GLES30.glUniformMatrix4fv(locMvp, 1, false, lightMVP, 0)
            lib.shrine.draw()
        }
        // Overhead Great Bell shadow drifting subtly across the center altar
        val bellSwing = sin(sim.menuOrbitTime * 1.1f) * 4.5f + (1f - sim.bellCharge) * sin(sim.menuOrbitTime * 14f) * 12f
        Matrix.setIdentityM(modelM, 0)
        Matrix.translateM(modelM, 0, 0f, if (isCathedral) 19.5f else 17.5f, 0f)
        Matrix.rotateM(modelM, 0, bellSwing, 0f, 0f, 1f)
        Matrix.scaleM(modelM, 0, 0.85f, 0.85f, 0.85f)
        Matrix.multiplyMM(lightMVP, 0, lightVP, 0, modelM, 0)
        GLES30.glUniformMatrix4fv(locMvp, 1, false, lightMVP, 0)
        lib.bell.draw()
    }

    private fun renderArenaWorld(
        isCathedral: Boolean, arc: Float, actIndex: Int,
        lR: Float, lG: Float, lB: Float,
        fR: Float, fG: Float, fB: Float
    ) {
        val lib = meshes ?: return
        val tex = textures ?: return

        // 1. Living Abyss Floor
        val fl = progFloor!!
        fl.use()
        Matrix.setIdentityM(modelM, 0)
        Matrix.multiplyMM(lightMVP, 0, lightVP, 0, modelM, 0)
        GLES30.glUniformMatrix4fv(fl.loc("uModel"), 1, false, modelM, 0)
        GLES30.glUniformMatrix4fv(fl.loc("uViewProj"), 1, false, viewProjM, 0)
        GLES30.glUniformMatrix4fv(fl.loc("uLightMVP"), 1, false, lightMVP, 0)
        GLES30.glUniform3f(fl.loc("uCamPos"), sim.camX, sim.camY, sim.camZ)
        GLES30.glUniform3f(fl.loc("uLightDir"), 0.415f, 0.830f, 0.377f)
        GLES30.glUniform3f(fl.loc("uLightColor"), lR, lG, lB)
        GLES30.glUniform3f(fl.loc("uFogColor"), fR, fG, fB)
        GLES30.glUniform1f(fl.loc("uTime"), sim.menuOrbitTime)
        GLES30.glUniform1f(fl.loc("uArc"), arc)
        GLES30.glUniform1f(fl.loc("uActTheme"), actIndex.toFloat())
        GLES30.glUniform1f(fl.loc("uArenaRadius"), GameSimulation.ARENA_RADIUS)
        GLES30.glUniform1i(fl.loc("uParallaxSteps"), currentPreset.parallaxSteps)
        GLES30.glUniform1i(fl.loc("uUseShadow"), if (activeShadowSize > 0) 1 else 0)
        GLES30.glUniform1f(fl.loc("uShadowSize"), activeShadowSize.toFloat())

        for (i in 0 until 4) {
            ripplesFlat[i * 4] = sim.ripX[i]
            ripplesFlat[i * 4 + 1] = sim.ripZ[i]
            ripplesFlat[i * 4 + 2] = sim.ripRadius[i]
            ripplesFlat[i * 4 + 3] = sim.ripStrength[i]
            rippleColsFlat[i * 3] = sim.ripColorR[i]
            rippleColsFlat[i * 3 + 1] = sim.ripColorG[i]
            rippleColsFlat[i * 3 + 2] = sim.ripColorB[i]
        }
        GLES30.glUniform4fv(fl.loc("uRipples"), 4, ripplesFlat, 0)
        GLES30.glUniform3fv(fl.loc("uRippleColors"), 4, rippleColsFlat, 0)

        for (i in 0 until 16) {
            decalsFlat[i * 4] = sim.decX[i]
            decalsFlat[i * 4 + 1] = sim.decZ[i]
            decalsFlat[i * 4 + 2] = sim.decRadius[i]
            decalsFlat[i * 4 + 3] = sim.decAlpha[i]
        }
        GLES30.glUniform4fv(fl.loc("uDecals"), 16, decalsFlat, 0)
        GLES30.glUniform1fv(fl.loc("uDecalKinds"), 16, sim.decKind, 0)
        uploadDynamicLights(fl, zero = false)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.basaltAlbedo)
        GLES30.glUniform1i(fl.loc("uAlbedo"), 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.basaltNormalHeight)
        GLES30.glUniform1i(fl.loc("uNormalHeight"), 1)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.basaltRoughness)
        GLES30.glUniform1i(fl.loc("uRoughness"), 2)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE3)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.detailNormal)
        GLES30.glUniform1i(fl.loc("uDetailNormal"), 3)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE4)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (shadowTex != 0) shadowTex else tex.basaltAlbedo)
        GLES30.glUniform1i(fl.loc("uShadowMap"), 4)

        lib.arenaFloor.draw()

        // 2. Arena Architecture (Open Abyss Obelisks OR Cathedral Pillars/Arches/Banners/Bell)
        val ar = progArena!!
        ar.use()
        GLES30.glUniformMatrix4fv(ar.loc("uViewProj"), 1, false, viewProjM, 0)
        GLES30.glUniform3f(ar.loc("uCamPos"), sim.camX, sim.camY, sim.camZ)
        GLES30.glUniform3f(ar.loc("uLightDir"), 0.415f, 0.830f, 0.377f)
        GLES30.glUniform3f(ar.loc("uLightColor"), lR, lG, lB)
        GLES30.glUniform3f(ar.loc("uFogColor"), fR, fG, fB)
        GLES30.glUniform1f(ar.loc("uTime"), sim.menuOrbitTime)
        uploadDynamicLights(ar, zero = false)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.bronzeAlbedo)
        GLES30.glUniform1i(ar.loc("uAlbedo"), 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.bronzeNormalHeight)
        GLES30.glUniform1i(ar.loc("uNormalHeight"), 1)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.detailNormal)
        GLES30.glUniform1i(ar.loc("uDetailNormal"), 2)

        // Act-distinct distant architecture tinting & emissive mood
        val spireTintR = when (actIndex) { 1 -> 0.24f; 2 -> 0.14f; else -> 0.18f }
        val spireTintG = when (actIndex) { 1 -> 0.14f; 2 -> 0.16f; else -> 0.18f }
        val spireTintB = when (actIndex) { 1 -> 0.12f; 2 -> 0.24f; else -> 0.20f }
        val spireEmR = when (actIndex) { 1 -> 0.085f; 2 -> 0.014f; else -> 0.018f }
        val spireEmG = when (actIndex) { 1 -> 0.022f; 2 -> 0.018f; else -> 0.012f }
        val spireEmB = when (actIndex) { 1 -> 0.008f; 2 -> 0.042f; else -> 0.014f }
        val spireScaleY = when (actIndex) { 1 -> 0.92f; 2 -> 1.24f; else -> 1.0f }

        // Distant monumental obelisks & abyssal horizon spires framing the r=42 arena
        for (i in 0 until 8) {
            val a = (i / 8f) * 6.28318f + 0.2f
            val r = 64f + (i % 2) * 16f
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, cos(a) * r, -12f + (i % 3) * 2.5f, sin(a) * r)
            Matrix.rotateM(modelM, 0, (i * 45f), 0f, 1f, 0f)
            Matrix.scaleM(modelM, 0, 1.0f, spireScaleY, 1.0f)
            GLES30.glUniformMatrix4fv(ar.loc("uModel"), 1, false, modelM, 0)
            GLES30.glUniform1f(ar.loc("uSwayAmount"), 0f)
            GLES30.glUniform3f(ar.loc("uTint"), spireTintR * 1.32f, spireTintG * 1.32f, spireTintB * 1.32f)
            GLES30.glUniform3f(ar.loc("uEmissive"), spireEmR, spireEmG, spireEmB)
            GLES30.glUniform1f(ar.loc("uMetallic"), if (actIndex == 1) 0.62f else 0.26f)
            lib.obelisk.draw()
        }
        for (i in 0 until 10) {
            val a = (i / 10f) * 6.28318f + 0.11f
            val r = 84f + (i % 3) * 10f
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, cos(a) * r, -18f + (i % 2) * 3f, sin(a) * r)
            Matrix.rotateM(modelM, 0, (i * 36f), 0f, 1f, 0f)
            Matrix.scaleM(modelM, 0, 1.0f, spireScaleY * 1.06f, 1.0f)
            GLES30.glUniformMatrix4fv(ar.loc("uModel"), 1, false, modelM, 0)
            GLES30.glUniform1f(ar.loc("uSwayAmount"), 0f)
            GLES30.glUniform3f(ar.loc("uTint"), spireTintR, spireTintG, spireTintB)
            GLES30.glUniform3f(ar.loc("uEmissive"), spireEmR * 0.9f, spireEmG * 0.9f, spireEmB * 0.9f)
            GLES30.glUniform1f(ar.loc("uMetallic"), if (actIndex == 1) 0.58f else 0.30f)
            lib.distantSpire.draw()
        }

        if (isCathedral) {
            // Monumental blackened-iron/bone pillars at perimeter (r=41.2)
            for (i in 0 until 8) {
                val a = (i / 8f) * 6.28318f
                val px = cos(a) * 41.2f
                val pz = sin(a) * 41.2f
                Matrix.setIdentityM(modelM, 0)
                Matrix.translateM(modelM, 0, px, 0f, pz)
                GLES30.glUniformMatrix4fv(ar.loc("uModel"), 1, false, modelM, 0)
                GLES30.glUniform1f(ar.loc("uSwayAmount"), 0f)
                GLES30.glUniform3f(ar.loc("uTint"), 0.42f, 0.38f, 0.34f)
                GLES30.glUniform3f(ar.loc("uEmissive"), 0.02f, 0.012f, 0.012f)
                GLES30.glUniform1f(ar.loc("uMetallic"), 0.48f)
                lib.column.draw()

                // Tattered blood-soaked banners inside every other pillar
                if (i % 2 == 0) {
                    Matrix.setIdentityM(modelM, 0)
                    Matrix.translateM(modelM, 0, cos(a) * 39.2f, 17.8f, sin(a) * 39.2f)
                    Matrix.rotateM(modelM, 0, -Math.toDegrees(a.toDouble()).toFloat() + 90f, 0f, 1f, 0f)
                    GLES30.glUniformMatrix4fv(ar.loc("uModel"), 1, false, modelM, 0)
                    GLES30.glUniform1f(ar.loc("uSwayAmount"), 0.48f)
                    GLES30.glUniform3f(ar.loc("uTint"), 0.38f, 0.07f, 0.08f)
                    GLES30.glUniform3f(ar.loc("uEmissive"), 0.04f, 0.008f, 0.008f)
                    GLES30.glUniform1f(ar.loc("uMetallic"), 0.08f)
                    lib.banner.draw()
                }
            }
            // Gothic overhead arches spanning the grand nave
            for (k in 0 until 2) {
                Matrix.setIdentityM(modelM, 0)
                Matrix.translateM(modelM, 0, 0f, 18.5f, 0f)
                Matrix.rotateM(modelM, 0, k * 90f, 0f, 1f, 0f)
                GLES30.glUniformMatrix4fv(ar.loc("uModel"), 1, false, modelM, 0)
                GLES30.glUniform1f(ar.loc("uSwayAmount"), 0f)
                GLES30.glUniform3f(ar.loc("uTint"), 0.36f, 0.33f, 0.30f)
                GLES30.glUniform3f(ar.loc("uEmissive"), 0.015f, 0.012f, 0.012f)
                GLES30.glUniform1f(ar.loc("uMetallic"), 0.42f)
                lib.cathedralArch.draw()
            }
        }

        // Zone tactical covers: Krypta Kości pillars/sarcophagi, Kuźnia Rdzy iron barriers, Rów Krwi monoliths
        for (obs in ArenaLayout.obstacles) {
            val gy = ArenaLayout.groundHeightAt(obs.x, obs.z)
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, obs.x, gy, obs.z)
            if (!obs.isCircle && obs.halfD > obs.halfW) {
                Matrix.rotateM(modelM, 0, 90f, 0f, 1f, 0f)
            }
            GLES30.glUniformMatrix4fv(ar.loc("uModel"), 1, false, modelM, 0)
            GLES30.glUniform1f(ar.loc("uSwayAmount"), 0f)
            val archMulR = when (actIndex) { 1 -> 1.18f; 2 -> 0.80f; else -> 1.0f }
            val archMulG = when (actIndex) { 1 -> 0.84f; 2 -> 0.88f; else -> 1.0f }
            val archMulB = when (actIndex) { 1 -> 0.72f; 2 -> 1.16f; else -> 1.0f }
            when (obs.kind) {
                ObstacleKind.PILLAR -> {
                    GLES30.glUniform3f(ar.loc("uTint"), 0.50f * archMulR, 0.46f * archMulG, 0.38f * archMulB) // Pale dirty bone-limestone
                    GLES30.glUniform3f(ar.loc("uEmissive"), 0.012f * archMulR, 0.010f * archMulG, 0.008f * archMulB)
                    GLES30.glUniform1f(ar.loc("uMetallic"), 0.14f)
                    lib.coverPillar.draw()
                }
                ObstacleKind.SARCOPHAGUS -> {
                    GLES30.glUniform3f(ar.loc("uTint"), 0.44f * archMulR, 0.40f * archMulG, 0.35f * archMulB) // Weathered crypt stone
                    GLES30.glUniform3f(ar.loc("uEmissive"), 0.010f * archMulR, 0.008f * archMulG, 0.006f * archMulB)
                    GLES30.glUniform1f(ar.loc("uMetallic"), 0.18f)
                    lib.sarcophagusWall.draw()
                }
                ObstacleKind.IRON_BARRIER -> {
                    GLES30.glUniform3f(ar.loc("uTint"), 0.32f * archMulR, 0.18f * archMulG, 0.13f * archMulB) // Oxidized rust & blackened iron
                    GLES30.glUniform3f(ar.loc("uEmissive"), if (actIndex == 1) 0.055f else 0.020f, 0.008f, 0.004f)
                    GLES30.glUniform1f(ar.loc("uMetallic"), 0.78f)
                    lib.ironBarrier.draw()
                }
                ObstacleKind.MONOLITH -> {
                    GLES30.glUniform3f(ar.loc("uTint"), 0.22f * archMulR, 0.16f * archMulG, 0.17f * archMulB) // Blood-stained obsidian
                    GLES30.glUniform3f(ar.loc("uEmissive"), 0.032f * archMulR, 0.006f, if (actIndex == 2) 0.028f else 0.008f)
                    GLES30.glUniform1f(ar.loc("uMetallic"), 0.34f)
                    lib.monolith.draw()
                }
            }
        }

        // Active destructible Ossuary Totems (bone & rusted iron cages pulsing dried blood)
        for (t in 0 until GameSimulation.MAX_TOTEMS) {
            if (!sim.totemActive[t]) continue
            val pulse = 0.55f + 0.45f * sin(sim.menuOrbitTime * 4.5f + t * 1.4f)
            val flash = sim.totemHitFlash[t]
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, sim.totemX[t], sim.totemY[t], sim.totemZ[t])
            Matrix.rotateM(modelM, 0, t * 45f, 0f, 1f, 0f)
            GLES30.glUniformMatrix4fv(ar.loc("uModel"), 1, false, modelM, 0)
            GLES30.glUniform1f(ar.loc("uSwayAmount"), 0f)
            GLES30.glUniform3f(ar.loc("uTint"), 0.56f + flash * 0.4f, 0.44f, 0.36f)
            GLES30.glUniform3f(ar.loc("uEmissive"), (0.58f + flash * 1.2f) * pulse, 0.10f + flash * 0.6f, 0.08f)
            GLES30.glUniform1f(ar.loc("uMetallic"), 0.42f)
            lib.ossuaryTotem.draw()
        }

        // Destructible Volatile Blood Urns (ribbed crimson vessels that detonate on shot)
        for (u in 0 until GameSimulation.MAX_URNS) {
            if (!sim.urnActive[u]) continue
            val pulse = 0.65f + 0.35f * sin(sim.menuOrbitTime * 5.2f + u * 1.15f)
            val flash = sim.urnHitFlash[u]
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, sim.urnX[u], sim.urnY[u], sim.urnZ[u])
            Matrix.rotateM(modelM, 0, u * 60f, 0f, 1f, 0f)
            GLES30.glUniformMatrix4fv(ar.loc("uModel"), 1, false, modelM, 0)
            GLES30.glUniform1f(ar.loc("uSwayAmount"), 0f)
            GLES30.glUniform3f(ar.loc("uTint"), 0.34f + flash * 0.45f, 0.12f + flash * 0.25f, 0.13f + flash * 0.20f)
            GLES30.glUniform3f(ar.loc("uEmissive"), (0.85f + flash * 1.5f) * pulse, 0.16f + flash * 0.7f, 0.06f)
            GLES30.glUniform1f(ar.loc("uMetallic"), 0.68f)
            lib.reliquaryUrn.draw()
        }

        // 4 Arcane Pylons in ECLIPSE_ALTAR arena
        if (sim.settings.arena == ArenaType.ECLIPSE_ALTAR) {
            val pPulse = if (sim.pylonBoostActive) 0.90f else 0.38f + 0.14f * sin(sim.menuOrbitTime * 3.4f)
            for (a in sim.pylonAngles) {
                val px = cos(a) * sim.pylonRadius
                val pz = sin(a) * sim.pylonRadius
                Matrix.setIdentityM(modelM, 0)
                Matrix.translateM(modelM, 0, px, ArenaLayout.groundHeightAt(px, pz), pz)
                GLES30.glUniformMatrix4fv(ar.loc("uModel"), 1, false, modelM, 0)
                GLES30.glUniform1f(ar.loc("uSwayAmount"), 0f)
                GLES30.glUniform3f(ar.loc("uTint"), 0.26f, 0.19f, 0.18f)
                GLES30.glUniform3f(ar.loc("uEmissive"), 0.56f * pPulse, 0.11f * pPulse, 0.09f * pPulse)
                GLES30.glUniform1f(ar.loc("uMetallic"), 0.76f)
                lib.pylon.draw()
            }
        }

        // Dark patinated Cathedral Bell high overhead
        val bellSwing = sin(sim.menuOrbitTime * 1.1f) * 4.5f + (1f - sim.bellCharge) * sin(sim.menuOrbitTime * 14f) * 12f
        val bellGlow = if (sim.bellCharge >= 0.99f) 0.48f + 0.28f * sin(sim.menuOrbitTime * 3f) else 0.08f
        Matrix.setIdentityM(modelM, 0)
        Matrix.translateM(modelM, 0, 0f, if (isCathedral) 19.5f else 17.5f, 0f)
        Matrix.rotateM(modelM, 0, bellSwing, 0f, 0f, 1f)
        Matrix.scaleM(modelM, 0, 0.85f, 0.85f, 0.85f)
        GLES30.glUniformMatrix4fv(ar.loc("uModel"), 1, false, modelM, 0)
        GLES30.glUniform1f(ar.loc("uSwayAmount"), 0f)
        GLES30.glUniform3f(ar.loc("uTint"), 0.36f, 0.26f, 0.19f)
        GLES30.glUniform3f(ar.loc("uEmissive"), 0.20f * bellGlow, 0.08f * bellGlow, 0.025f * bellGlow)
        GLES30.glUniform1f(ar.loc("uMetallic"), 0.92f)
        lib.bell.draw()

        // Active Roguelike Shrines & Artifact Chests on the arena
        if (sim.shrineActive) {
            val sPulse = 0.60f + 0.30f * sin(sim.menuOrbitTime * 4.2f)
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, sim.shrineX, ArenaLayout.groundHeightAt(sim.shrineX, sim.shrineZ), sim.shrineZ)
            Matrix.rotateM(modelM, 0, sim.menuOrbitTime * 28f, 0f, 1f, 0f)
            GLES30.glUniformMatrix4fv(ar.loc("uModel"), 1, false, modelM, 0)
            GLES30.glUniform1f(ar.loc("uSwayAmount"), 0f)
            when (sim.shrineKind) {
                0 -> {
                    GLES30.glUniform3f(ar.loc("uTint"), 0.42f, 0.32f, 0.18f)
                    GLES30.glUniform3f(ar.loc("uEmissive"), 0.72f * sPulse, 0.48f * sPulse, 0.12f * sPulse)
                }
                1 -> {
                    GLES30.glUniform3f(ar.loc("uTint"), 0.34f, 0.10f, 0.12f)
                    GLES30.glUniform3f(ar.loc("uEmissive"), 0.80f * sPulse, 0.12f * sPulse, 0.14f * sPulse)
                }
                else -> {
                    GLES30.glUniform3f(ar.loc("uTint"), 0.18f, 0.28f, 0.30f)
                    GLES30.glUniform3f(ar.loc("uEmissive"), 0.18f * sPulse, 0.56f * sPulse, 0.66f * sPulse)
                }
            }
            GLES30.glUniform1f(ar.loc("uMetallic"), 0.84f)
            lib.shrine.draw()
        }

    }

    private fun renderEnemies(
        lR: Float, lG: Float, lB: Float,
        fR: Float, fG: Float, fB: Float
    ) {
        val en = progEnemy ?: return
        val lib = meshes ?: return
        val tex = textures ?: return
        en.use()
        GLES30.glUniformMatrix4fv(en.loc("uViewProj"), 1, false, viewProjM, 0)
        GLES30.glUniform3f(en.loc("uCamPos"), sim.camX, sim.camY, sim.camZ)
        GLES30.glUniform3f(en.loc("uLightDir"), 0.415f, 0.830f, 0.377f)
        GLES30.glUniform3f(en.loc("uFogColor"), fR, fG, fB)
        GLES30.glUniform1f(en.loc("uTime"), sim.menuOrbitTime)
        uploadDynamicLights(en, zero = false)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.detailNormal)
        GLES30.glUniform1i(en.loc("uDetailNormal"), 0)

        for (i in 0 until GameSimulation.MAX_ENEMIES) {
            if (!sim.eActive[i]) continue
            val kind = sim.eKind[i]
            val elite = EliteAffix.entries[sim.eElite[i]]
            val scale = when {
                kind == EnemyKind.ARCHON.id -> 1.18f + if (sim.eBossPhase[i] == 2) 0.12f else 0f
                kind == EnemyKind.GATEKEEPER.id -> 1.28f + if (sim.eBossPhase[i] == 2) 0.10f else 0f
                kind == EnemyKind.EXECUTIONER.id -> 1.38f
                kind == EnemyKind.IRON_PHALANX.id -> 1.24f
                kind == EnemyKind.HERALD.id || kind == EnemyKind.MATRIARCH.id || kind == EnemyKind.INQUISITOR.id -> 1.16f
                kind == EnemyKind.PLAGUE_CENSER.id -> 1.12f
                kind == EnemyKind.JUGGERNAUT.id -> if (elite != EliteAffix.NONE) 1.22f else 1.08f
                kind == EnemyKind.ASH_MARKSMAN.id -> if (elite != EliteAffix.NONE) 1.20f else 1.05f
                kind == EnemyKind.CINDER_MITE.id -> if (elite != EliteAffix.NONE) 0.85f else 0.68f
                elite != EliteAffix.NONE -> 1.22f
                else -> 1.0f
            }

            val d = sim.eDissolve[i].coerceIn(0f, 1f)
            val groundY = ArenaLayout.groundHeightAt(sim.eX[i], sim.eZ[i])
            val renderY = if (d > 0f) {
                val slump = d * d
                sim.eY[i] + (groundY - sim.eY[i]) * (slump * 0.78f) - slump * 0.45f
            } else {
                sim.eY[i]
            }
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, sim.eX[i], renderY, sim.eZ[i])
            Matrix.rotateM(modelM, 0, Math.toDegrees(sim.eYaw[i].toDouble()).toFloat(), 0f, 1f, 0f)
            if (d > 0f) {
                val tiltEase = 1f - (1f - d) * (1f - d)
                val dirSign = if (sim.eDeathTiltDir[i] == 0f) 1f else sim.eDeathTiltDir[i]
                Matrix.rotateM(modelM, 0, tiltEase * 68f, 1f, 0f, 0f)
                Matrix.rotateM(modelM, 0, tiltEase * 24f * dirSign, 0f, 0f, 1f)
            } else {
                val hunchDeg = sim.eTelegraph[i] * 16f - sim.eHitFlash[i] * 11f
                val swayRoll = sin(sim.menuOrbitTime * 3.4f + sim.ePulsePhase[i]) * 4.5f
                Matrix.rotateM(modelM, 0, hunchDeg, 1f, 0f, 0f)
                Matrix.rotateM(modelM, 0, swayRoll, 0f, 0f, 1f)
            }
            val deathScale = if (d > 0f) scale * (1f - d * 0.18f) else scale
            Matrix.scaleM(modelM, 0, deathScale, deathScale, deathScale)
            GLES30.glUniformMatrix4fv(en.loc("uModel"), 1, false, modelM, 0)

            // Physical blood-horror materials: bone, blackened iron, oxidized rust, dried blood
            when (kind) {
                EnemyKind.SQUID.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.20f, 0.17f, 0.18f)
                EnemyKind.SPIDER.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.34f, 0.29f, 0.24f) // Pale bone chitin
                EnemyKind.ORACLE.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.24f, 0.21f, 0.18f) // Old brass stone
                EnemyKind.CULTIST.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.38f, 0.33f, 0.26f) // Yellowed bone robe
                EnemyKind.WRAITH.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.16f, 0.18f, 0.20f) // Cold ash shroud
                EnemyKind.JUGGERNAUT.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.22f, 0.16f, 0.13f) // Rusted iron
                EnemyKind.LEECH.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.28f, 0.11f, 0.11f) // Coagulated blood
                EnemyKind.SERAPH.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.34f, 0.28f, 0.20f) // Burnt brass
                EnemyKind.SENTINEL.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.20f, 0.17f, 0.15f) // Forged iron
                EnemyKind.HERALD.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.28f, 0.17f, 0.12f) // Charred bronze
                EnemyKind.MATRIARCH.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.30f, 0.16f, 0.15f) // Bone & clot
                EnemyKind.INQUISITOR.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.28f, 0.24f, 0.22f) // Ash bone mantle
                EnemyKind.SAPPER.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.19f, 0.19f, 0.18f) // Iron mine hull
                EnemyKind.MORTAR.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.24f, 0.19f, 0.14f) // Oxidized bronze
                EnemyKind.RIFTWEAVER.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.18f, 0.16f, 0.20f) // Basalt carapace
                EnemyKind.HARPOONER.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.22f, 0.20f, 0.19f) // Chain iron
                EnemyKind.GATEKEEPER.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.16f, 0.18f, 0.19f) // Dark gate iron
                EnemyKind.CINDER_MITE.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.26f, 0.13f, 0.10f) // Charred ember chitin
                EnemyKind.ASH_MARKSMAN.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.30f, 0.27f, 0.25f) // Bleached ash shroud & rail
                EnemyKind.IRON_PHALANX.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.21f, 0.20f, 0.22f) // Riveted tower-shield iron
                EnemyKind.PLAGUE_CENSER.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.20f, 0.23f, 0.18f) // Verdigris patinated brass
                EnemyKind.EXECUTIONER.id -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.22f, 0.11f, 0.12f) // Blood-soaked executioner plate
                else -> GLES30.glUniform3f(en.loc("uBaseColor"), 0.22f, 0.14f, 0.13f)
            }
            val isIntroFocus = sim.mode == GameMode.CUTSCENE_BOSS && i == sim.bossCutsceneFocusIdx
            val outlineBoost = 0.62f + sim.settings.enemyOutlineBoost * 0.72f
            val aliveRimDamp = if (d > 0f) (1f - d * 0.90f).coerceAtLeast(0.05f) else 1f
            val rimBoost = (if (isIntroFocus) 1.28f else 0.92f) * outlineBoost * aliveRimDamp
            if (kind == EnemyKind.ARCHON.id) {
                if (sim.eBossPhase[i] == 2) {
                    GLES30.glUniform3f(en.loc("uRimColor"), 0.88f * rimBoost, 0.20f * rimBoost, 0.14f * rimBoost)
                } else {
                    GLES30.glUniform3f(en.loc("uRimColor"), 0.78f * rimBoost, 0.52f * rimBoost, 0.20f * rimBoost)
                }
            } else if (kind == EnemyKind.GATEKEEPER.id) {
                if (sim.eBossPhase[i] == 2) {
                    GLES30.glUniform3f(en.loc("uRimColor"), 0.26f * rimBoost, 0.76f * rimBoost, 0.84f * rimBoost)
                } else {
                    GLES30.glUniform3f(en.loc("uRimColor"), 0.34f * rimBoost, 0.58f * rimBoost, 0.68f * rimBoost)
                }
            } else if (elite != EliteAffix.NONE) {
                val r = ((elite.colorHex shr 16) and 0xFF) / 255f
                val g = ((elite.colorHex shr 8) and 0xFF) / 255f
                val b = (elite.colorHex and 0xFF) / 255f
                GLES30.glUniform3f(en.loc("uRimColor"), r * 0.82f * rimBoost, g * 0.82f * rimBoost, b * 0.82f * rimBoost)
            } else {
                when (kind) {
                    EnemyKind.SQUID.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.52f * rimBoost, 0.24f * rimBoost, 0.22f * rimBoost)
                    EnemyKind.SPIDER.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.58f * rimBoost, 0.22f * rimBoost, 0.18f * rimBoost)
                    EnemyKind.ORACLE.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.56f * rimBoost, 0.42f * rimBoost, 0.28f * rimBoost)
                    EnemyKind.CULTIST.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.58f * rimBoost, 0.48f * rimBoost, 0.36f * rimBoost)
                    EnemyKind.WRAITH.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.42f * rimBoost, 0.56f * rimBoost, 0.62f * rimBoost)
                    EnemyKind.LEECH.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.68f * rimBoost, 0.16f * rimBoost, 0.16f * rimBoost)
                    EnemyKind.SERAPH.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.68f * rimBoost, 0.52f * rimBoost, 0.24f * rimBoost)
                    EnemyKind.SENTINEL.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.60f * rimBoost, 0.36f * rimBoost, 0.18f * rimBoost)
                    EnemyKind.HERALD.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.80f * rimBoost, 0.38f * rimBoost, 0.14f * rimBoost)
                    EnemyKind.MATRIARCH.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.78f * rimBoost, 0.18f * rimBoost, 0.22f * rimBoost)
                    EnemyKind.INQUISITOR.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.62f * rimBoost, 0.38f * rimBoost, 0.54f * rimBoost)
                    EnemyKind.SAPPER.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.52f * rimBoost, 0.56f * rimBoost, 0.58f * rimBoost)
                    EnemyKind.MORTAR.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.72f * rimBoost, 0.40f * rimBoost, 0.16f * rimBoost)
                    EnemyKind.RIFTWEAVER.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.48f * rimBoost, 0.30f * rimBoost, 0.62f * rimBoost)
                    EnemyKind.HARPOONER.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.44f * rimBoost, 0.56f * rimBoost, 0.60f * rimBoost)
                    EnemyKind.GATEKEEPER.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.34f * rimBoost, 0.58f * rimBoost, 0.68f * rimBoost)
                    EnemyKind.CINDER_MITE.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.92f * rimBoost, 0.38f * rimBoost, 0.12f * rimBoost)
                    EnemyKind.ASH_MARKSMAN.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.42f * rimBoost, 0.74f * rimBoost, 0.88f * rimBoost)
                    EnemyKind.IRON_PHALANX.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.78f * rimBoost, 0.62f * rimBoost, 0.32f * rimBoost)
                    EnemyKind.PLAGUE_CENSER.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.48f * rimBoost, 0.84f * rimBoost, 0.38f * rimBoost)
                    EnemyKind.EXECUTIONER.id -> GLES30.glUniform3f(en.loc("uRimColor"), 0.92f * rimBoost, 0.16f * rimBoost, 0.24f * rimBoost)
                    else -> GLES30.glUniform3f(en.loc("uRimColor"), 0.64f * rimBoost, 0.36f * rimBoost, 0.18f * rimBoost)
                }
            }
            GLES30.glUniform1f(en.loc("uHpRatio"), (sim.eHp[i] / max(1f, sim.eMaxHp[i])).coerceIn(0f, 1f))
            GLES30.glUniform1f(en.loc("uHitFlash"), sim.eHitFlash[i])
            GLES30.glUniform1f(en.loc("uDissolve"), sim.eDissolve[i])
            GLES30.glUniform1f(en.loc("uTelegraph"), sim.eTelegraph[i])
            GLES30.glUniform1f(en.loc("uPulsePhase"), sim.ePulsePhase[i])
            val moveSpeedNorm = (kotlin.math.hypot(sim.eVx[i], sim.eVz[i]) / 8.5f).coerceIn(0f, 1.45f)
            GLES30.glUniform1f(en.loc("uMovePhase"), sim.eMovePhase[i])
            GLES30.glUniform1f(en.loc("uMoveSpeedNorm"), if (d > 0f) 0f else moveSpeedNorm)
            GLES30.glUniform1f(en.loc("uAttackRecoil"), sim.eAttackRecoil[i])
            GLES30.glUniform1i(en.loc("uEnemyArchetype"), enemyArchetypeFor(kind))
            GLES30.glUniform1i(en.loc("uStatusFlags"), sim.eStatus[i])

            when (kind) {
                EnemyKind.SQUID.id -> lib.squid.draw()
                EnemyKind.SPIDER.id -> lib.spider.draw()
                EnemyKind.ORACLE.id -> lib.oracle.draw()
                EnemyKind.CULTIST.id -> lib.cultist.draw()
                EnemyKind.WRAITH.id -> lib.wraith.draw()
                EnemyKind.JUGGERNAUT.id -> lib.juggernaut.draw()
                EnemyKind.LEECH.id -> lib.leech.draw()
                EnemyKind.SERAPH.id -> lib.seraph.draw()
                EnemyKind.SENTINEL.id -> lib.sentinel.draw()
                EnemyKind.HERALD.id -> lib.herald.draw()
                EnemyKind.MATRIARCH.id -> lib.matriarch.draw()
                EnemyKind.INQUISITOR.id -> lib.inquisitor.draw()
                EnemyKind.SAPPER.id -> lib.sapper.draw()
                EnemyKind.MORTAR.id -> lib.mortar.draw()
                EnemyKind.RIFTWEAVER.id -> lib.riftweaver.draw()
                EnemyKind.HARPOONER.id -> lib.harpooner.draw()
                EnemyKind.GATEKEEPER.id -> lib.gatekeeper.draw()
                EnemyKind.CINDER_MITE.id -> lib.cinderMite.draw()
                EnemyKind.ASH_MARKSMAN.id -> lib.ashMarksman.draw()
                EnemyKind.IRON_PHALANX.id -> lib.ironPhalanx.draw()
                EnemyKind.PLAGUE_CENSER.id -> lib.plagueCenser.draw()
                EnemyKind.EXECUTIONER.id -> lib.executioner.draw()
                else -> lib.archon.draw()
            }
        }
    }

    private fun enemyArchetypeFor(kindId: Int): Int = when (kindId) {
        EnemyKind.SPIDER.id,
        EnemyKind.CINDER_MITE.id,
        EnemyKind.MATRIARCH.id -> 1

        EnemyKind.CULTIST.id,
        EnemyKind.JUGGERNAUT.id,
        EnemyKind.INQUISITOR.id,
        EnemyKind.ASH_MARKSMAN.id,
        EnemyKind.IRON_PHALANX.id,
        EnemyKind.EXECUTIONER.id -> 2

        EnemyKind.SERAPH.id,
        EnemyKind.HERALD.id -> 3

        else -> 0
    }

    private fun renderPhantoms() {
        val em = progEmissive ?: return
        val lib = meshes ?: return
        var anyActive = false
        for (i in 0 until GameSimulation.MAX_PHANTOMS) {
            if (sim.phActive[i]) {
                anyActive = true
                break
            }
        }
        if (!anyActive) return

        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        em.use()
        GLES30.glUniformMatrix4fv(em.loc("uViewProj"), 1, false, viewProjM, 0)
        GLES30.glUniform3f(em.loc("uCamPos"), sim.camX, sim.camY, sim.camZ)
        val locModel = em.loc("uModel")
        val locCol = em.loc("uColor")

        for (i in 0 until GameSimulation.MAX_PHANTOMS) {
            if (!sim.phActive[i]) continue
            val dissolving = sim.phDissolving[i]
            val dissolveProg = sim.phDissolveProg[i].coerceIn(0f, 1f)
            val maxL = sim.phMaxLife[i].coerceAtLeast(0.1f)
            val lifeFrac = (sim.phLife[i] / maxL).coerceIn(0f, 1f)
            val fade = sin(lifeFrac * Math.PI.toFloat()).coerceIn(0f, 1f)
            val flicker = if (dissolving) {
                (1f - dissolveProg) * (0.35f + 0.65f * sin(sim.menuOrbitTime * 52f + i * 4.3f))
            } else {
                0.66f + 0.34f * sin(sim.menuOrbitTime * 27f + sim.phPhase[i] * 3.1f)
            }
            var alpha = (fade * (0.36f + 0.18f * flicker)).coerceIn(0.04f, 0.60f)
            if (dissolving) {
                alpha *= (1f - dissolveProg).coerceAtLeast(0f)
            }

            val kind = sim.phKind[i]
            val baseScale = when (kind) {
                EnemyKind.ARCHON.id, EnemyKind.GATEKEEPER.id, EnemyKind.SERAPH.id, EnemyKind.EXECUTIONER.id -> 1.34f
                EnemyKind.HERALD.id, EnemyKind.MATRIARCH.id, EnemyKind.INQUISITOR.id, EnemyKind.JUGGERNAUT.id, EnemyKind.IRON_PHALANX.id, EnemyKind.PLAGUE_CENSER.id -> 1.22f
                EnemyKind.CINDER_MITE.id -> 0.85f
                else -> 1.12f
            }
            val twitchJitter = if (dissolving) 0.28f else 0.14f
            val jitterX = sin(sim.menuOrbitTime * 28f + sim.phPhase[i] * 2.3f) * twitchJitter
            val jitterZ = cos(sim.menuOrbitTime * 24f + sim.phPhase[i] * 1.9f) * twitchJitter
            val jitterY = cos(sim.menuOrbitTime * 17f + i * 2.1f) * (twitchJitter * 0.75f)

            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, sim.phX[i] + jitterX, sim.phY[i] + jitterY, sim.phZ[i])
            Matrix.rotateM(modelM, 0, Math.toDegrees(sim.phYaw[i].toDouble()).toFloat(), 0f, 1f, 0f)

            // Towering distorted vertical elongation and ethereal vaporization stretch
            val stretchPulse = 1.22f + 0.18f * sin(sim.menuOrbitTime * 8f + sim.phPhase[i])
            val stretchY = baseScale * (stretchPulse + if (dissolving) dissolveProg * 1.45f else 0f)
            val scaleXZ = baseScale * (1.04f + if (dissolving) dissolveProg * 0.65f else 0f)
            Matrix.scaleM(modelM, 0, scaleXZ, stretchY, scaleXZ)
            GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)

            // Spectral bruised violet / blood-ink phantom hue shifting to inky shadow soot
            if (dissolving) {
                GLES30.glUniform4f(locCol, 0.10f * flicker, 0.03f * flicker, 0.16f * flicker, alpha)
            } else if (i % 2 == 0) {
                GLES30.glUniform4f(locCol, 0.58f * flicker, 0.14f, 0.94f * flicker, alpha)
            } else {
                GLES30.glUniform4f(locCol, 0.94f * flicker, 0.08f, 0.26f * flicker, alpha)
            }

            when (kind) {
                EnemyKind.CULTIST.id -> lib.cultist.draw()
                EnemyKind.SQUID.id -> lib.squid.draw()
                EnemyKind.SPIDER.id -> lib.spider.draw()
                EnemyKind.INQUISITOR.id -> lib.inquisitor.draw()
                EnemyKind.HERALD.id -> lib.herald.draw()
                EnemyKind.MATRIARCH.id -> lib.matriarch.draw()
                EnemyKind.GATEKEEPER.id -> lib.gatekeeper.draw()
                EnemyKind.ARCHON.id -> lib.archon.draw()
                EnemyKind.SERAPH.id -> lib.seraph.draw()
                EnemyKind.ORACLE.id -> lib.oracle.draw()
                EnemyKind.JUGGERNAUT.id -> lib.juggernaut.draw()
                EnemyKind.ASH_MARKSMAN.id -> lib.ashMarksman.draw()
                EnemyKind.IRON_PHALANX.id -> lib.ironPhalanx.draw()
                EnemyKind.PLAGUE_CENSER.id -> lib.plagueCenser.draw()
                EnemyKind.EXECUTIONER.id -> lib.executioner.draw()
                EnemyKind.CINDER_MITE.id -> lib.cinderMite.draw()
                else -> lib.wraith.draw()
            }
        }

        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun renderGemsAndProjectiles() {
        val em = progEmissive ?: return
        val lib = meshes ?: return
        em.use()
        GLES30.glUniformMatrix4fv(em.loc("uViewProj"), 1, false, viewProjM, 0)
        GLES30.glUniform3f(em.loc("uCamPos"), sim.camX, sim.camY, sim.camZ)
        val locModel = em.loc("uModel")
        val locCol = em.loc("uColor")

        // Copper / Gold HDR XP Gems
        for (i in 0 until GameSimulation.MAX_GEMS) {
            if (!sim.gActive[i]) continue
            Matrix.setIdentityM(modelM, 0)
            val bob = sin(sim.gPhase[i]) * 0.14f
            Matrix.translateM(modelM, 0, sim.gX[i], sim.gY[i] + bob, sim.gZ[i])
            Matrix.rotateM(modelM, 0, sim.gPhase[i] * 75f, 0f, 1f, 0f)
            if (sim.gValue[i] == 99) {
                // Radiant Crimson Blood Vitality Orb
                Matrix.scaleM(modelM, 0, 1.35f, 1.35f, 1.35f)
                GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                GLES30.glUniform4f(locCol, 2.25f, 0.25f, 0.35f, 1f)
            } else {
                GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                val boost = if (sim.gValue[i] > 1) 1.95f else 1.48f
                GLES30.glUniform4f(locCol, 1.0f * boost, 0.72f * boost, 0.22f * boost, 1f)
            }
            lib.gem.draw()
        }

        // Floating Ritual Relics (Fury / Blood / Storm)
        for (i in 0 until GameSimulation.MAX_RELICS) {
            if (!sim.relActive[i]) continue
            val bob = 1.15f + sin(sim.menuOrbitTime * 3.6f + i * 2.1f) * 0.22f
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, sim.relX[i], bob, sim.relZ[i])
            Matrix.rotateM(modelM, 0, sim.menuOrbitTime * 95f + i * 45f, 0f, 1f, 0f)
            Matrix.scaleM(modelM, 0, 1.85f, 1.85f, 1.85f)
            GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
            when (sim.relKind[i]) {
                0 -> GLES30.glUniform4f(locCol, 2.5f, 1.35f, 0.25f, 1f) // Fury (Gold-Ember)
                1 -> GLES30.glUniform4f(locCol, 2.6f, 0.28f, 0.35f, 1f) // Blood (Crimson)
                else -> GLES30.glUniform4f(locCol, 0.32f, 2.15f, 2.45f, 1f) // Storm (Cyan)
            }
            lib.gem.draw()
        }

        // Arena hazard telegraphs: pulse before impact, then become solid temporary spike pylons.
        for (i in 0 until GameSimulation.MAX_HAZARDS) {
            if (!sim.hActive[i]) continue
            val telegraph = sim.hTimer[i] > 0f
            val pulse = (0.72f + 0.28f * sin(sim.menuOrbitTime * 8f + sim.hAngle[i]))
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, sim.hX[i], 0.10f, sim.hZ[i])
            Matrix.rotateM(modelM, 0, Math.toDegrees(sim.hAngle[i].toDouble()).toFloat(), 0f, 1f, 0f)
            Matrix.scaleM(modelM, 0, sim.hRadius[i], 0.035f, sim.hRadius[i])
            GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
            when (sim.hType[i]) {
                1 -> GLES30.glUniform4f(locCol, 0.18f * pulse, 1.35f * pulse, 1.75f * pulse, 1f)
                2 -> GLES30.glUniform4f(locCol, 1.75f * pulse, 0.28f * pulse, 2.15f * pulse, 1f)
                else -> GLES30.glUniform4f(locCol, 2.15f * pulse, 0.24f * pulse, 0.16f * pulse, 1f)
            }
            lib.sphere.draw()
            if (sim.hType[i] == 2) {
                // Toxic crimson-violet outer sigil ring around plague pool
                Matrix.setIdentityM(modelM, 0)
                Matrix.translateM(modelM, 0, sim.hX[i], 0.16f, sim.hZ[i])
                Matrix.rotateM(modelM, 0, sim.menuOrbitTime * 48f + i * 25f, 0f, 1f, 0f)
                Matrix.scaleM(modelM, 0, sim.hRadius[i] * 1.02f, 0.35f, sim.hRadius[i] * 1.02f)
                GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                GLES30.glUniform4f(locCol, 0.85f * pulse, 2.05f * pulse, 0.55f * pulse, 1f)
                lib.impactRing.draw()
            }
            if (!telegraph && sim.hType[i] == 1) {
                for (pillar in 0 until 4) {
                    val a = sim.hAngle[i] + pillar * (Math.PI.toFloat() * 0.5f)
                    Matrix.setIdentityM(modelM, 0)
                    Matrix.translateM(
                        modelM, 0,
                        sim.hX[i] + cos(a) * sim.hRadius[i] * 0.72f,
                        0.96f,
                        sim.hZ[i] + sin(a) * sim.hRadius[i] * 0.72f
                    )
                    Matrix.rotateM(modelM, 0, Math.toDegrees(a.toDouble()).toFloat(), 0f, 1f, 0f)
                    Matrix.scaleM(modelM, 0, 0.13f, 0.12f, 0.13f)
                    GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                    GLES30.glUniform4f(locCol, 0.14f, 1.05f, 1.55f, 1f)
                    lib.column.draw()
                }
            }
        }

        // Distinct 3D projectiles: crescents, lances, spinning sawblades, mortar flasks, harpoons, frost shards, prism orbs, sonic rings & layered orbs
        for (i in 0 until GameSimulation.MAX_PROJ) {
            if (!sim.pActive[i]) continue
            val s = sim.pRadius[i]
            val vx = sim.pVx[i]; val vy = sim.pVy[i]; val vz = sim.pVz[i]
            val spd = kotlin.math.sqrt(vx * vx + vy * vy + vz * vz).coerceAtLeast(0.01f)
            val yawDeg = Math.toDegrees(kotlin.math.atan2(-vx.toDouble(), -vz.toDouble())).toFloat()
            val pitchDeg = Math.toDegrees(kotlin.math.asin((vy / spd).coerceIn(-1f, 1f).toDouble())).toFloat()
            val vKind = sim.pVisualKind[i]
            val colGain = if (sim.pFriendly[i]) 1.15f else 1.05f

            when (vKind) {
                1 -> {
                    // Sweeping crescent void blade
                    Matrix.setIdentityM(modelM, 0)
                    Matrix.translateM(modelM, 0, sim.pX[i], sim.pY[i], sim.pZ[i])
                    Matrix.rotateM(modelM, 0, yawDeg, 0f, 1f, 0f)
                    Matrix.rotateM(modelM, 0, pitchDeg, 1f, 0f, 0f)
                    val roll = sin(sim.menuOrbitTime * 9f + i * 1.4f) * 18f
                    Matrix.rotateM(modelM, 0, roll, 0f, 0f, 1f)
                    Matrix.scaleM(modelM, 0, s * 2.1f, s * 1.05f, s * 1.85f)
                    GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                    GLES30.glUniform4f(locCol, sim.pColorR[i] * colGain, sim.pColorG[i] * colGain, sim.pColorB[i] * colGain, 1f)
                    lib.projCrescent.draw()
                }
                2 -> {
                    // Elongated needle/lance aligned along trajectory
                    Matrix.setIdentityM(modelM, 0)
                    Matrix.translateM(modelM, 0, sim.pX[i], sim.pY[i], sim.pZ[i])
                    Matrix.rotateM(modelM, 0, yawDeg, 0f, 1f, 0f)
                    Matrix.rotateM(modelM, 0, pitchDeg, 1f, 0f, 0f)
                    val stretch = (1.35f + spd * 0.018f).coerceIn(1.35f, 2.75f)
                    Matrix.scaleM(modelM, 0, s * 1.15f, s * 1.15f, s * stretch)
                    GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                    GLES30.glUniform4f(locCol, sim.pColorR[i] * colGain, sim.pColorG[i] * colGain, sim.pColorB[i] * colGain, 1f)
                    lib.projLance.draw()
                }
                3 -> {
                    // High-speed spinning serrated sawblade / boomerang cleaver
                    Matrix.setIdentityM(modelM, 0)
                    Matrix.translateM(modelM, 0, sim.pX[i], sim.pY[i], sim.pZ[i])
                    Matrix.rotateM(modelM, 0, yawDeg, 0f, 1f, 0f)
                    Matrix.rotateM(modelM, 0, pitchDeg * 0.4f, 1f, 0f, 0f)
                    Matrix.rotateM(modelM, 0, (sim.menuOrbitTime * 960f + i * 51f) % 360f, 0f, 1f, 0f)
                    Matrix.scaleM(modelM, 0, s * 2.15f, s * 1.25f, s * 2.15f)
                    GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                    GLES30.glUniform4f(locCol, sim.pColorR[i] * 1.22f, sim.pColorG[i] * 1.22f, sim.pColorB[i] * 1.22f, 1f)
                    lib.projSawblade.draw()
                }
                4 -> {
                    // Tumbling parabolic mortar shell / censer flask with incandescent band
                    Matrix.setIdentityM(modelM, 0)
                    Matrix.translateM(modelM, 0, sim.pX[i], sim.pY[i], sim.pZ[i])
                    Matrix.rotateM(modelM, 0, (sim.menuOrbitTime * 340f + i * 37f) % 360f, 1f, 0.7f, 0.25f)
                    val shellScale = (s * 1.45f).coerceAtLeast(0.32f)
                    Matrix.scaleM(modelM, 0, shellScale, shellScale, shellScale)
                    GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                    GLES30.glUniform4f(locCol, sim.pColorR[i] * 1.15f, sim.pColorG[i] * 1.15f, sim.pColorB[i] * 1.15f, 1f)
                    lib.projMortarShell.draw()
                }
                5 -> {
                    // Velocity-aligned barbed harpoon / iron stake
                    Matrix.setIdentityM(modelM, 0)
                    Matrix.translateM(modelM, 0, sim.pX[i], sim.pY[i], sim.pZ[i])
                    Matrix.rotateM(modelM, 0, yawDeg, 0f, 1f, 0f)
                    Matrix.rotateM(modelM, 0, pitchDeg, 1f, 0f, 0f)
                    Matrix.scaleM(modelM, 0, s * 1.35f, s * 1.35f, s * 1.85f)
                    GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                    GLES30.glUniform4f(locCol, sim.pColorR[i] * colGain, sim.pColorG[i] * colGain, sim.pColorB[i] * colGain, 1f)
                    lib.projHarpoon.draw()
                }
                6 -> {
                    // Spinning frost spire crystal
                    Matrix.setIdentityM(modelM, 0)
                    Matrix.translateM(modelM, 0, sim.pX[i], sim.pY[i], sim.pZ[i])
                    Matrix.rotateM(modelM, 0, yawDeg, 0f, 1f, 0f)
                    Matrix.rotateM(modelM, 0, pitchDeg, 1f, 0f, 0f)
                    Matrix.rotateM(modelM, 0, (sim.menuOrbitTime * 480f + i * 29f) % 360f, 0f, 0f, 1f)
                    Matrix.scaleM(modelM, 0, s * 1.45f, s * 1.45f, s * 1.75f)
                    GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                    GLES30.glUniform4f(locCol, sim.pColorR[i] * 1.25f, sim.pColorG[i] * 1.25f, sim.pColorB[i] * 1.25f, 1f)
                    lib.projFrostCrystal.draw()
                }
                7 -> {
                    // Pulsing prismatic shard orb + luminous outer ring
                    val pulse = 0.94f + 0.16f * sin(sim.menuOrbitTime * 18f + i * 1.7f)
                    Matrix.setIdentityM(modelM, 0)
                    Matrix.translateM(modelM, 0, sim.pX[i], sim.pY[i], sim.pZ[i])
                    Matrix.rotateM(modelM, 0, (sim.menuOrbitTime * 310f + i * 43f) % 360f, 0.5f, 1f, 0.3f)
                    Matrix.scaleM(modelM, 0, s * 1.45f * pulse, s * 1.45f * pulse, s * 1.45f * pulse)
                    GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                    GLES30.glUniform4f(locCol, sim.pColorR[i] * 1.28f, sim.pColorG[i] * 1.28f, sim.pColorB[i] * 1.28f, 1f)
                    lib.projPrismOrb.draw()
                }
                8 -> {
                    // Expanding sonic echo pulse ring (Cantor / Bell resonance)
                    Matrix.setIdentityM(modelM, 0)
                    Matrix.translateM(modelM, 0, sim.pX[i], sim.pY[i], sim.pZ[i])
                    Matrix.rotateM(modelM, 0, yawDeg, 0f, 1f, 0f)
                    Matrix.rotateM(modelM, 0, 90f + pitchDeg, 1f, 0f, 0f)
                    val ringScale = (s * 2.0f).coerceAtLeast(0.45f)
                    Matrix.scaleM(modelM, 0, ringScale, ringScale * 0.65f, ringScale)
                    GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                    GLES30.glUniform4f(locCol, sim.pColorR[i] * 1.22f, sim.pColorG[i] * 1.22f, sim.pColorB[i] * 1.22f, 1f)
                    lib.impactRing.draw()
                }
                else -> {
                    if (sim.pFriendly[i]) {
                        Matrix.setIdentityM(modelM, 0)
                        Matrix.translateM(modelM, 0, sim.pX[i], sim.pY[i], sim.pZ[i])
                        Matrix.rotateM(modelM, 0, yawDeg, 0f, 1f, 0f)
                        Matrix.rotateM(modelM, 0, pitchDeg, 1f, 0f, 0f)
                        val stretch = (1.15f + spd * 0.016f).coerceIn(1.2f, 2.35f)
                        Matrix.scaleM(modelM, 0, s * 0.92f, s * 0.92f, s * stretch)
                        GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                        GLES30.glUniform4f(locCol, sim.pColorR[i] * 1.1f, sim.pColorG[i] * 1.1f, sim.pColorB[i] * 1.1f, 1f)
                        lib.projBolt.draw()
                    } else {
                        val pulse = 0.92f + 0.14f * sin(sim.menuOrbitTime * 16f + i * 2.1f)
                        Matrix.setIdentityM(modelM, 0)
                        Matrix.translateM(modelM, 0, sim.pX[i], sim.pY[i], sim.pZ[i])
                        Matrix.scaleM(modelM, 0, s * pulse, s * pulse, s * pulse)
                        GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                        GLES30.glUniform4f(locCol, sim.pColorR[i], sim.pColorG[i], sim.pColorB[i], 1f)
                        lib.sphere.draw()
                        if (s >= 0.40f) {
                            Matrix.setIdentityM(modelM, 0)
                            Matrix.translateM(modelM, 0, sim.pX[i], sim.pY[i], sim.pZ[i])
                            Matrix.scaleM(modelM, 0, s * 0.56f, s * 0.56f, s * 0.56f)
                            GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                            GLES30.glUniform4f(locCol, 2.2f, 1.95f, 1.55f, 1f)
                            lib.sphere.draw()
                        }
                    }
                }
            }
        }
    }

    private fun renderParticles() {
        val em = progEmissive ?: return
        val lib = meshes ?: return
        em.use()
        GLES30.glUniformMatrix4fv(em.loc("uViewProj"), 1, false, viewProjM, 0)
        GLES30.glUniform3f(em.loc("uCamPos"), sim.camX, sim.camY, sim.camZ)
        val locModel = em.loc("uModel")
        val locCol = em.loc("uColor")

        val cap = currentPreset.maxParticles
        for (i in 0 until cap) {
            if (!sim.ptActive[i]) continue
            val ratio = (sim.ptLife[i] / max(0.01f, sim.ptMaxLife[i])).coerceIn(0f, 1f)
            val s = sim.ptSize[i] * (0.38f + 0.62f * ratio)
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, sim.ptX[i], sim.ptY[i], sim.ptZ[i])
            if (i >= 96) {
                val pKind = sim.ptKind[i].toInt()
                val vx = sim.ptVx[i]; val vy = sim.ptVy[i]; val vz = sim.ptVz[i]
                val spd = kotlin.math.sqrt(vx * vx + vy * vy + vz * vz)
                if (pKind in 2..3) {
                    // Tumbling physical bone shards & rusted iron flakes (matte, non-glowing)
                    Matrix.rotateM(modelM, 0, sim.menuOrbitTime * 290f + i * 37f, 1f, 0.6f, 0.2f)
                    val stretch = if (pKind == 2) 1.9f else 1.35f
                    Matrix.scaleM(modelM, 0, s * 0.78f, s * 0.45f, s * stretch)
                    GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                    val fade = (0.35f + 0.65f * ratio)
                    GLES30.glUniform4f(locCol, sim.ptR[i] * fade, sim.ptG[i] * fade, sim.ptB[i] * fade, 1f)
                    lib.sparkShard.draw()
                } else if (pKind == 1) {
                    // Dark coagulated blood droplets stretched by velocity
                    if (spd > 0.35f) {
                        val yawDeg = Math.toDegrees(kotlin.math.atan2(-vx.toDouble(), -vz.toDouble())).toFloat()
                        val pitchDeg = Math.toDegrees(kotlin.math.asin((vy / spd).coerceIn(-1f, 1f).toDouble())).toFloat()
                        Matrix.rotateM(modelM, 0, yawDeg, 0f, 1f, 0f)
                        Matrix.rotateM(modelM, 0, pitchDeg, 1f, 0f, 0f)
                        Matrix.scaleM(modelM, 0, s * 0.85f, s * 0.85f, s * (1.0f + spd * 0.08f).coerceIn(1.0f, 2.2f))
                    } else {
                        Matrix.scaleM(modelM, 0, s * 1.15f, s * 0.45f, s * 1.15f)
                    }
                    GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                    GLES30.glUniform4f(locCol, sim.ptR[i] * ratio, sim.ptG[i] * ratio, sim.ptB[i] * ratio, 1f)
                    lib.sphere.draw()
                } else if (pKind == 4) {
                    // Expanding dark ash puff
                    val puffScale = s * (1.0f + (1f - ratio) * 1.9f)
                    Matrix.scaleM(modelM, 0, puffScale, puffScale, puffScale)
                    GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                    GLES30.glUniform4f(locCol, sim.ptR[i] * ratio, sim.ptG[i] * ratio, sim.ptB[i] * ratio, 1f)
                    lib.sphere.draw()
                } else if (pKind == 5) {
                    // Tumbling crystalline frost splinter shard
                    Matrix.rotateM(modelM, 0, (sim.menuOrbitTime * 420f + i * 53f) % 360f, 0.7f, 1f, 0.4f)
                    Matrix.scaleM(modelM, 0, s * 0.95f, s * 0.95f, s * 1.45f)
                    GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                    val fade = 0.45f + 0.55f * ratio
                    GLES30.glUniform4f(locCol, sim.ptR[i] * fade, sim.ptG[i] * fade, sim.ptB[i] * fade, 1f)
                    lib.projFrostCrystal.draw()
                } else if (pKind == 6) {
                    // High-energy lightning / prismatic arc streak stretched along velocity
                    if (spd > 0.35f) {
                        val yawDeg = Math.toDegrees(kotlin.math.atan2(-vx.toDouble(), -vz.toDouble())).toFloat()
                        val pitchDeg = Math.toDegrees(kotlin.math.asin((vy / spd).coerceIn(-1f, 1f).toDouble())).toFloat()
                        Matrix.rotateM(modelM, 0, yawDeg, 0f, 1f, 0f)
                        Matrix.rotateM(modelM, 0, pitchDeg, 1f, 0f, 0f)
                        val arcStretch = (1.45f + spd * 0.16f).coerceIn(1.45f, 4.0f)
                        Matrix.scaleM(modelM, 0, s * 0.72f, s * 0.72f, s * arcStretch)
                    } else {
                        Matrix.scaleM(modelM, 0, s * 1.2f, s * 1.2f, s * 1.2f)
                    }
                    GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                    GLES30.glUniform4f(locCol, sim.ptR[i] * (0.5f + 0.8f * ratio), sim.ptG[i] * (0.5f + 0.8f * ratio), sim.ptB[i] * (0.5f + 0.8f * ratio), 1f)
                    lib.sparkShard.draw()
                } else if (pKind == 7) {
                    // Expanding 3D horizontal impact/guard-break shockwave ring
                    val expand = s * (0.50f + (1f - ratio) * 2.75f)
                    Matrix.rotateM(modelM, 0, (i * 47f) % 360f, 0f, 1f, 0f)
                    Matrix.scaleM(modelM, 0, expand, s * 0.38f, expand)
                    GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                    GLES30.glUniform4f(locCol, sim.ptR[i] * ratio, sim.ptG[i] * ratio, sim.ptB[i] * ratio, 1f)
                    lib.impactRing.draw()
                } else if (pKind == 8) {
                    // Glowing thermal ember cinders with thermal buoyancy stretch and emissive pulsing
                    val pulse = 1.0f + 0.22f * kotlin.math.sin((sim.runTime * 24f + i.toFloat()).toDouble()).toFloat()
                    if (spd > 0.25f) {
                        val yawDeg = Math.toDegrees(kotlin.math.atan2(-vx.toDouble(), -vz.toDouble())).toFloat()
                        val pitchDeg = Math.toDegrees(kotlin.math.asin((vy / spd).coerceIn(-1f, 1f).toDouble())).toFloat()
                        Matrix.rotateM(modelM, 0, yawDeg, 0f, 1f, 0f)
                        Matrix.rotateM(modelM, 0, pitchDeg, 1f, 0f, 0f)
                        val arcStretch = (1.15f + spd * 0.16f).coerceIn(1.15f, 3.2f)
                        Matrix.scaleM(modelM, 0, s * pulse * 0.88f, s * pulse * 0.88f, s * pulse * arcStretch)
                    } else {
                        Matrix.scaleM(modelM, 0, s * pulse, s * pulse, s * pulse)
                    }
                    GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                    val emberGlow = 0.65f + 0.65f * ratio
                    GLES30.glUniform4f(locCol, sim.ptR[i] * emberGlow, sim.ptG[i] * emberGlow, sim.ptB[i] * emberGlow, 1f)
                    lib.sparkShard.draw()
                } else {
                    if (spd > 0.35f) {
                        val yawDeg = Math.toDegrees(kotlin.math.atan2(-vx.toDouble(), -vz.toDouble())).toFloat()
                        val pitchDeg = Math.toDegrees(kotlin.math.asin((vy / spd).coerceIn(-1f, 1f).toDouble())).toFloat()
                        Matrix.rotateM(modelM, 0, yawDeg, 0f, 1f, 0f)
                        Matrix.rotateM(modelM, 0, pitchDeg, 1f, 0f, 0f)
                        val streak = (1.0f + spd * 0.11f).coerceIn(1.0f, 3.0f)
                        Matrix.scaleM(modelM, 0, s * 0.82f, s * 0.82f, s * streak)
                    } else {
                        Matrix.scaleM(modelM, 0, s, s, s)
                    }
                    GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                    GLES30.glUniform4f(locCol, sim.ptR[i] * ratio, sim.ptG[i] * ratio, sim.ptB[i] * ratio, 1f)
                    lib.sparkShard.draw()
                }
            } else {
                Matrix.scaleM(modelM, 0, s, s, s)
                GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
                GLES30.glUniform4f(locCol, sim.ptR[i] * ratio, sim.ptG[i] * ratio, sim.ptB[i] * ratio, 1f)
                lib.gem.draw()
            }
        }
    }

    private fun renderCathedralLightShafts(actIndex: Int) {
        val sh = progShaft ?: return
        val lib = meshes ?: return
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        sh.use()
        GLES30.glUniformMatrix4fv(sh.loc("uViewProj"), 1, false, viewProjM, 0)
        GLES30.glUniform3f(sh.loc("uCamPos"), sim.camX, sim.camY, sim.camZ)
        val (sr, sg, sb, sa) = when (actIndex) {
            1 -> floatArrayOf(0.54f, 0.16f, 0.10f, 0.068f) // Akt II blood forge rust beams
            2 -> floatArrayOf(0.24f, 0.30f, 0.48f, 0.062f) // Akt III cold eclipse moonlight
            else -> floatArrayOf(0.32f, 0.34f, 0.40f, 0.055f) // Akt I cold ash crypt
        }
        val locModel = sh.loc("uModel")
        val locCol = sh.loc("uColor")
        val locAlpha = sh.loc("uAlpha")

        // Central eclipse god-ray shaft
        GLES30.glUniform3f(locCol, sr, sg, sb)
        GLES30.glUniform1f(locAlpha, sa)
        Matrix.setIdentityM(modelM, 0)
        Matrix.translateM(modelM, 0, 0f, -0.5f, 0f)
        GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
        lib.lightShaft.draw()

        // Two subtle angled flanking shafts framing the ritual perimeter
        val drift = sin(sim.menuOrbitTime * 0.22f) * 2.5f
        GLES30.glUniform3f(locCol, sr * 0.72f + 0.14f, sg * 0.85f + 0.09f, sb * 0.78f + 0.04f)
        GLES30.glUniform1f(locAlpha, sa * 0.58f)
        for (side in -1..1 step 2) {
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, side * 12.5f + drift * side, -0.4f, -7.5f)
            Matrix.rotateM(modelM, 0, side * -12f, 0f, 0f, 1f)
            Matrix.scaleM(modelM, 0, 0.58f, 1.05f, 0.58f)
            GLES30.glUniformMatrix4fv(locModel, 1, false, modelM, 0)
            lib.lightShaft.draw()
        }

        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun populateDynamicLights(isCathedral: Boolean) {
        // Light 0: Player muzzle / Ultimate flash light projecting ahead of camera
        val fwdX = -sin(sim.camYaw) * cos(sim.camPitch)
        val fwdY = sin(sim.camPitch)
        val fwdZ = -cos(sim.camYaw) * cos(sim.camPitch)
        val flashEnergy = max(sim.lastFlashStrength * 1.65f, sim.weaponFirePulse * 1.55f) +
            (if (sim.ultActiveTimer > 0f) 0.85f else 0f)
        dynLightPosFlat[0] = sim.camX + fwdX * 1.35f
        dynLightPosFlat[1] = (sim.camY + fwdY * 1.35f).coerceAtLeast(0.6f)
        dynLightPosFlat[2] = sim.camZ + fwdZ * 1.35f
        dynLightPosFlat[3] = 8.5f + (if (sim.ultActiveTimer > 0f) 4.5f else 0f)
        dynLightColFlat[0] = sim.lastFlashR * flashEnergy
        dynLightColFlat[1] = sim.lastFlashG * flashEnergy
        dynLightColFlat[2] = sim.lastFlashB * flashEnergy
        dynLightColFlat[3] = if (flashEnergy > 0.02f) 1f else 0f

        // Light 1: Weapon / Alt-Fire / Bell impact blast light in world space
        val impE = sim.weaponImpactIntensity.coerceIn(0f, 1.5f) * 2.15f
        dynLightPosFlat[4] = sim.weaponImpactX
        dynLightPosFlat[5] = sim.weaponImpactY.coerceAtLeast(0.8f)
        dynLightPosFlat[6] = sim.weaponImpactZ
        dynLightPosFlat[7] = 10.5f + impE * 2.2f
        dynLightColFlat[4] = sim.weaponImpactColorR * impE
        dynLightColFlat[5] = sim.weaponImpactColorG * impE
        dynLightColFlat[6] = sim.weaponImpactColorB * impE
        dynLightColFlat[7] = if (impE > 0.02f) 1f else 0f

        // Dedicated theatrical key + rim lighting during live 3D boss intro showcase
        val introIdx = sim.bossCutsceneFocusIdx
        val introSpec = sim.bossCutsceneKind?.bossIntroSpec()
        if (sim.mode == GameMode.CUTSCENE_BOSS && introIdx in 0 until GameSimulation.MAX_ENEMIES && sim.eActive[introIdx] && introSpec != null) {
            val bx = sim.eX[introIdx]
            val by = sim.eY[introIdx]
            val bz = sim.eZ[introIdx]
            val pr = ((introSpec.primaryHex shr 16) and 0xFF) / 255f
            val pg = ((introSpec.primaryHex shr 8) and 0xFF) / 255f
            val pb = (introSpec.primaryHex and 0xFF) / 255f
            val sr = ((introSpec.secondaryHex shr 16) and 0xFF) / 255f
            val sg = ((introSpec.secondaryHex shr 8) and 0xFF) / 255f
            val sb = (introSpec.secondaryHex and 0xFF) / 255f
            val sweepPulse = 0.88f + 0.24f * sin(sim.cutsceneTimer * 5.0f)

            // Light 1: dramatic front/three-quarter key spotlight between camera and boss
            dynLightPosFlat[4] = sim.camX * 0.45f + bx * 0.55f
            dynLightPosFlat[5] = (by + 1.65f).coerceAtLeast(2.2f)
            dynLightPosFlat[6] = sim.camZ * 0.45f + bz * 0.55f
            dynLightPosFlat[7] = 16.5f
            dynLightColFlat[4] = pr * 2.15f * sweepPulse
            dynLightColFlat[5] = pg * 2.15f * sweepPulse
            dynLightColFlat[6] = pb * 2.15f * sweepPulse
            dynLightColFlat[7] = 1f

            // Light 2: strong secondary halo glow behind/above boss silhouette
            val awayX = bx - sim.camX
            val awayZ = bz - sim.camZ
            val awayLen = kotlin.math.hypot(awayX, awayZ).coerceAtLeast(0.5f)
            dynLightPosFlat[8] = bx + (awayX / awayLen) * 2.4f
            dynLightPosFlat[9] = by + 2.1f
            dynLightPosFlat[10] = bz + (awayZ / awayLen) * 2.4f
            dynLightPosFlat[11] = 18.0f
            dynLightColFlat[8] = sr * 2.0f
            dynLightColFlat[9] = sg * 2.0f
            dynLightColFlat[10] = sb * 2.0f
            dynLightColFlat[11] = 1f
            return
        }

        // Light 2: Active Shrine OR Boss aura OR central Cathedral brazier glow
        val bossIdx = sim.activeBossSlot
        if (sim.shrineActive) {
            val pulse = 0.82f + 0.28f * sin(sim.menuOrbitTime * 4.2f)
            dynLightPosFlat[8] = sim.shrineX
            dynLightPosFlat[9] = 2.4f
            dynLightPosFlat[10] = sim.shrineZ
            dynLightPosFlat[11] = 12.0f
            when (sim.shrineKind) {
                0 -> { dynLightColFlat[8] = 1.65f * pulse; dynLightColFlat[9] = 1.05f * pulse; dynLightColFlat[10] = 0.25f * pulse }
                1 -> { dynLightColFlat[8] = 1.85f * pulse; dynLightColFlat[9] = 0.26f * pulse; dynLightColFlat[10] = 0.34f * pulse }
                else -> { dynLightColFlat[8] = 0.32f * pulse; dynLightColFlat[9] = 1.45f * pulse; dynLightColFlat[10] = 1.75f * pulse }
            }
            dynLightColFlat[11] = 1f
        } else if (bossIdx in 0 until GameSimulation.MAX_ENEMIES && sim.eActive[bossIdx]) {
            val isGatekeeper = sim.eKind[bossIdx] == EnemyKind.GATEKEEPER.id
            val rage = if (sim.eBossPhase[bossIdx] == 2) 1.35f else 1f
            dynLightPosFlat[8] = sim.eX[bossIdx]
            dynLightPosFlat[9] = sim.eY[bossIdx] + 1.5f
            dynLightPosFlat[10] = sim.eZ[bossIdx]
            dynLightPosFlat[11] = 14.0f
            if (isGatekeeper) {
                dynLightColFlat[8] = 0.32f
                dynLightColFlat[9] = (if (sim.eBossPhase[bossIdx] == 2) 1.95f else 1.45f) * rage
                dynLightColFlat[10] = 2.05f * rage
            } else {
                dynLightColFlat[8] = 1.85f * rage
                dynLightColFlat[9] = if (sim.eBossPhase[bossIdx] == 2) 0.32f else 0.92f
                dynLightColFlat[10] = 0.22f
            }
            dynLightColFlat[11] = 1f
        } else {
            val coldPulse = (0.72f + 0.16f * sin(sim.menuOrbitTime * 1.9f)) * (if (isCathedral) 1.05f else 0.78f)
            dynLightPosFlat[8] = 0f
            dynLightPosFlat[9] = 9.5f
            dynLightPosFlat[10] = 0f
            dynLightPosFlat[11] = 18.0f
            dynLightColFlat[8] = 0.24f * coldPulse
            dynLightColFlat[9] = 0.29f * coldPulse
            dynLightColFlat[10] = 0.38f * coldPulse
            dynLightColFlat[11] = 1f
        }
    }

    private fun uploadDynamicLights(prog: GlProgram, zero: Boolean) {
        val posSrc = if (zero) zeroDynLightFlat else dynLightPosFlat
        val colSrc = if (zero) zeroDynLightFlat else dynLightColFlat
        GLES30.glUniform4fv(prog.loc("uDynLightPos"), 3, posSrc, 0)
        GLES30.glUniform4fv(prog.loc("uDynLightCol"), 3, colSrc, 0)
    }

    private fun renderReactiveWeapon(aspect: Float) {
        val wp = progWeapon ?: return
        val lib = meshes ?: return
        val tex = textures ?: return
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        val isPortrait = aspect < 0.85f
        val fov = 62f
        val wx = if (isPortrait) 0.22f else 0.42f
        val wy = if (isPortrait) -0.32f else -0.35f
        val wz = if (isPortrait) -0.70f else -0.78f
        val wScale = 0.46f
        val yawDeg = if (isPortrait) 10f else -6f
        val recoil = sim.weaponRecoil.coerceIn(0f, 1.5f)
        val trigger = sim.weaponTriggerPull.coerceIn(0f, 1.2f)
        val boltSlide = sim.weaponBoltSlide.coerceIn(0f, 1.3f)
        val chamberGlow = sim.weaponChamberGlow.coerceIn(0f, 1.3f)
        val dashTilt = sim.dashWeaponTilt.coerceIn(-1.2f, 1.2f)
        val mad = sim.madnessIntensity.coerceIn(0f, 1f)
        val pulse = sim.phantomPulse.coerceIn(0f, 1f)
        val tremorScale = if (sim.settings.reducedShake) 0.2f else 1.0f
        val t = sim.menuOrbitTime
        val madAmp = (mad * 0.0045f + pulse * 0.0038f) * tremorScale
        val tremorX = (sin(t * 43f) * 0.6f + cos(t * 71f) * 0.4f) * madAmp
        val tremorY = (cos(t * 53f) * 0.6f + sin(t * 89f) * 0.4f) * madAmp
        val tremorRollDeg = sin(t * 37f) * (mad * 1.6f + pulse * 2.1f) * tremorScale
        // Multi-axis figure-8 stride bob, vertical velocity pitch dip, dash canting, sanity tremor & heavy recoil punch
        val bobX = cos(sim.walkBobPhase) * 0.012f
        val bobY = abs(sin(sim.walkBobPhase)) * 0.014f
        val airPitchDeg = (sim.vy * 0.55f).coerceIn(-6f, 6f)
        val rollDeg = -Math.toDegrees(sim.strafeTilt.toDouble()).toFloat() * 1.4f +
            dashTilt * 14.5f + tremorRollDeg +
            sin(t * 48f) * recoil * 3.4f +
            Math.toDegrees(sim.recoilRollOffset.toDouble()).toFloat() * 1.8f
        val kickBackZ = recoil * 0.145f
        val climbDeg = recoil * 15.8f

        Matrix.perspectiveM(projM, 0, fov, aspect, 0.05f, 10f)
        wp.use()
        Matrix.setIdentityM(modelM, 0)
        Matrix.translateM(
            modelM, 0,
            wx + sim.weaponSwayX * 0.72f + bobX + dashTilt * 0.032f + tremorX,
            wy + sim.weaponSwayY * 0.72f + bobY - recoil * 0.026f - abs(dashTilt) * 0.028f + tremorY,
            wz + kickBackZ
        )
        Matrix.rotateM(modelM, 0, climbDeg + airPitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(modelM, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelM, 0, rollDeg, 0f, 0f, 1f)
        Matrix.scaleM(modelM, 0, wScale, wScale, wScale)
        GLES30.glUniformMatrix4fv(wp.loc("uModel"), 1, false, modelM, 0)
        GLES30.glUniformMatrix4fv(wp.loc("uViewProj"), 1, false, projM, 0)
        GLES30.glUniform3f(wp.loc("uCamPos"), 0f, 0f, 0f)
        GLES30.glUniform3f(wp.loc("uFlashColor"), sim.lastFlashR, sim.lastFlashG, sim.lastFlashB)
        GLES30.glUniform1f(wp.loc("uFlashStrength"), sim.lastFlashStrength)
        GLES30.glUniform1f(wp.loc("uBloodEmber"), sim.bloodEmber)
        GLES30.glUniform1f(wp.loc("uUltCharge"), sim.ultCharge)
        GLES30.glUniform1f(wp.loc("uAltCharge"), sim.altFireCharge)
        GLES30.glUniform1f(wp.loc("uRecoil"), recoil)
        GLES30.glUniform1f(wp.loc("uOverdrive"), sim.runWeaponLevel.toFloat())
        GLES30.glUniform1f(wp.loc("uTime"), t)
        val activeWep = sim.settings.effectiveWeapon()
        val skin = sim.settings.effectiveWeaponSkin()
        val cHex = activeWep.colorHex
        val cR = ((cHex shr 16) and 0xFF) / 255f
        val cG = ((cHex shr 8) and 0xFF) / 255f
        val cB = (cHex and 0xFF) / 255f
        GLES30.glUniform3f(wp.loc("uClassColor"), cR, cG, cB)
        GLES30.glUniform3f(wp.loc("uSkinTint"), skin.tintR, skin.tintG, skin.tintB)
        GLES30.glUniform3f(wp.loc("uSkinGlow"), skin.glowR, skin.glowG, skin.glowB)
        GLES30.glUniform1f(wp.loc("uSkinMetal"), skin.metallicBoost)
        GLES30.glUniform1f(wp.loc("uSkinGlowScale"), skin.glowScale)
        GLES30.glUniform1i(wp.loc("uMatMode"), 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.bronzeAlbedo)
        GLES30.glUniform1i(wp.loc("uAlbedo"), 0)
        when (activeWep.id) {
            1 -> lib.weaponLancer.draw()
            2 -> lib.weaponReaper.draw()
            3 -> lib.weaponCantor.draw()
            4 -> lib.weaponSunburst.draw()
            5 -> lib.weaponMortar.draw()
            6 -> lib.weaponBastion.draw()
            7 -> lib.weaponStormGlaive.draw()
            8 -> lib.weaponAshCenser.draw()
            9 -> lib.weaponEclipseScythe.draw()
            10 -> lib.weaponPrismSplitter.draw()
            11 -> lib.weaponRimeConduit.draw()
            12 -> lib.weaponImpale.draw()
            13 -> lib.weaponRimeConduit.draw()
            14 -> lib.weaponPrismSplitter.draw()
            15 -> lib.weaponPenanceRipper.draw()
            else -> lib.weapon.draw()
        }

        // Blowback upper bolt carrier sliding backward to expose molten breech chamber
        System.arraycopy(modelM, 0, mvpM, 0, 16)
        Matrix.translateM(mvpM, 0, 0f, boltSlide * 0.008f, boltSlide * 0.165f)
        GLES30.glUniformMatrix4fv(wp.loc("uModel"), 1, false, mvpM, 0)
        lib.weaponBoltCarrier.draw()

        // Articulated mechanical trigger pull & upper iron hammer snap
        System.arraycopy(modelM, 0, mvpM, 0, 16)
        Matrix.translateM(mvpM, 0, 0f, 0.02f, 0.10f + trigger * 0.045f)
        Matrix.rotateM(mvpM, 0, -trigger * 28f, 1f, 0f, 0f)
        Matrix.translateM(mvpM, 0, 0f, -0.02f, -0.10f)
        GLES30.glUniformMatrix4fv(wp.loc("uModel"), 1, false, mvpM, 0)
        lib.weaponTriggerHammer.draw()

        // Dark leather & riveted blackened-iron gauntlet + articulated trigger finger
        GLES30.glUniform1i(wp.loc("uMatMode"), 1)
        System.arraycopy(modelM, 0, mvpM, 0, 16)
        Matrix.translateM(mvpM, 0, 0f, recoil * 0.005f + tremorY * 0.4f, recoil * 0.012f)
        GLES30.glUniformMatrix4fv(wp.loc("uModel"), 1, false, mvpM, 0)
        lib.weaponGauntlet.draw()

        System.arraycopy(modelM, 0, mvpM, 0, 16)
        Matrix.translateM(mvpM, 0, 0.068f, -0.082f, 0.135f + trigger * 0.016f)
        Matrix.rotateM(mvpM, 0, -trigger * 22f, 1f, 0f, 0f)
        Matrix.rotateM(mvpM, 0, trigger * 7f, 0f, 1f, 0f)
        Matrix.translateM(mvpM, 0, -0.068f, 0.082f, -0.135f)
        GLES30.glUniformMatrix4fv(wp.loc("uModel"), 1, false, mvpM, 0)
        lib.weaponTriggerFinger.draw()

        // Glowing breech chamber core, orbiting barrel rune ring & additive 3D muzzle flash cone
        val em = progEmissive ?: return
        em.use()
        GLES30.glUniformMatrix4fv(em.loc("uViewProj"), 1, false, projM, 0)
        GLES30.glUniform3f(em.loc("uCamPos"), 0f, 0f, 0f)

        if (chamberGlow > 0.04f || boltSlide > 0.05f) {
            val glowPower = max(chamberGlow, boltSlide * 0.72f).coerceIn(0f, 1.35f)
            System.arraycopy(modelM, 0, mvpM, 0, 16)
            GLES30.glUniformMatrix4fv(em.loc("uModel"), 1, false, mvpM, 0)
            GLES30.glUniform4f(
                em.loc("uColor"),
                1.75f * glowPower,
                0.26f * glowPower,
                0.08f * glowPower,
                1f
            )
            lib.weaponChamberCore.draw()
        }

        val ringZ = when (activeWep.id) {
            1, 12 -> -0.62f
            7, 8, 9, 10, 11, 13, 14, 15 -> -0.54f
            else -> -0.46f
        }
        val ringSpin = t * (85f + sim.altFireCharge * 115f + sim.runWeaponLevel * 42f + recoil * 280f)
        val ringScale = 0.88f + sim.runWeaponLevel * 0.08f + sim.altFireCharge * 0.08f
        System.arraycopy(modelM, 0, mvpM, 0, 16)
        Matrix.translateM(mvpM, 0, 0f, 0.025f, ringZ)
        Matrix.rotateM(mvpM, 0, ringSpin, 0f, 0f, 1f)
        Matrix.scaleM(mvpM, 0, ringScale, ringScale, ringScale)
        GLES30.glUniformMatrix4fv(em.loc("uModel"), 1, false, mvpM, 0)
        val ringBoost = 0.52f + sim.altFireCharge * 0.65f + (sim.runWeaponLevel - 1) * 0.28f + recoil * 0.85f
        GLES30.glUniform4f(em.loc("uColor"), cR * ringBoost, cG * ringBoost, cB * ringBoost, 1f)
        lib.weaponCoreRing.draw()

        val flareStrength = max(sim.lastFlashStrength, sim.weaponFirePulse * 0.95f)
        if (flareStrength > 0.08f) {
            val muzzleZ = when (activeWep.id) {
                1 -> -1.24f
                2 -> -0.70f
                3 -> -0.74f
                5 -> -0.78f
                6 -> -0.92f
                7 -> -1.12f
                8 -> -0.84f
                9 -> -0.98f
                10, 14 -> -0.88f
                11, 13 -> -0.96f
                12 -> -1.04f
                15 -> -0.82f
                else -> -0.84f
            }
            val flareScale = (0.45f + flareStrength * 0.62f).coerceIn(0.4f, 1.35f)
            System.arraycopy(modelM, 0, mvpM, 0, 16)
            Matrix.translateM(mvpM, 0, 0f, 0.03f, muzzleZ)
            Matrix.rotateM(mvpM, 0, (t * 920f) % 360f, 0f, 0f, 1f)
            Matrix.scaleM(mvpM, 0, flareScale, flareScale, flareScale * 1.15f)
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)
            GLES30.glDepthMask(false)
            GLES30.glDisable(GLES30.GL_CULL_FACE)
            GLES30.glUniformMatrix4fv(em.loc("uModel"), 1, false, mvpM, 0)
            GLES30.glUniform4f(
                em.loc("uColor"),
                sim.lastFlashR * flareStrength * 1.95f,
                sim.lastFlashG * flareStrength * 1.95f,
                sim.lastFlashB * flareStrength * 1.95f,
                1f
            )
            lib.muzzleFlare.draw()
            GLES30.glEnable(GLES30.GL_CULL_FACE)
            GLES30.glDepthMask(true)
            GLES30.glDisable(GLES30.GL_BLEND)
        }
    }

    private fun renderCodexScene(
        lR: Float, lG: Float, lB: Float,
        fR: Float, fG: Float, fB: Float
    ) {
        val lib = meshes ?: return
        val tex = textures ?: return
        val ar = progArena!!
        ar.use()
        Matrix.setIdentityM(modelM, 0)
        Matrix.translateM(modelM, 0, 0f, -0.55f, 0f)
        GLES30.glUniformMatrix4fv(ar.loc("uModel"), 1, false, modelM, 0)
        GLES30.glUniformMatrix4fv(ar.loc("uViewProj"), 1, false, viewProjM, 0)
        GLES30.glUniform3f(ar.loc("uCamPos"), 0f, 1.45f, 5.4f)
        GLES30.glUniform3f(ar.loc("uLightDir"), 0.5f, 0.9f, 0.6f)
        GLES30.glUniform3f(ar.loc("uLightColor"), lR, lG, lB)
        GLES30.glUniform3f(ar.loc("uFogColor"), fR, fG, fB)
        GLES30.glUniform1f(ar.loc("uSwayAmount"), 0f)
        GLES30.glUniform3f(ar.loc("uTint"), 0.35f, 0.32f, 0.38f)
        GLES30.glUniform3f(ar.loc("uEmissive"), 0.14f, 0.08f, 0.03f)
        GLES30.glUniform1f(ar.loc("uMetallic"), 0.65f)
        uploadDynamicLights(ar, zero = true)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.basaltAlbedo)
        GLES30.glUniform1i(ar.loc("uAlbedo"), 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.basaltNormalHeight)
        GLES30.glUniform1i(ar.loc("uNormalHeight"), 1)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.detailNormal)
        GLES30.glUniform1i(ar.loc("uDetailNormal"), 2)
        lib.pedestal.draw()

        // Featured rotatable enemy preview
        val en = progEnemy!!
        en.use()
        Matrix.setIdentityM(modelM, 0)
        Matrix.translateM(modelM, 0, 0f, 0.85f + sin(sim.menuOrbitTime * 1.6f) * 0.12f, 0f)
        Matrix.rotateM(modelM, 0, Math.toDegrees(sim.codexPitch.toDouble()).toFloat(), 1f, 0f, 0f)
        Matrix.rotateM(modelM, 0, Math.toDegrees(sim.codexYaw.toDouble()).toFloat(), 0f, 1f, 0f)
        GLES30.glUniformMatrix4fv(en.loc("uModel"), 1, false, modelM, 0)
        GLES30.glUniformMatrix4fv(en.loc("uViewProj"), 1, false, viewProjM, 0)
        GLES30.glUniform3f(en.loc("uCamPos"), 0f, 1.45f, 5.4f)
        GLES30.glUniform3f(en.loc("uLightDir"), 0.5f, 0.9f, 0.6f)
        GLES30.glUniform3f(en.loc("uFogColor"), fR, fG, fB)
        GLES30.glUniform1f(en.loc("uTime"), sim.menuOrbitTime)
        uploadDynamicLights(en, zero = true)
        GLES30.glUniform1f(en.loc("uPulsePhase"), 0f)
        GLES30.glUniform1f(en.loc("uHpRatio"), 0.72f)
        GLES30.glUniform1f(en.loc("uHitFlash"), 0f)
        GLES30.glUniform1f(en.loc("uDissolve"), 0f)
        GLES30.glUniform1f(en.loc("uTelegraph"), 0.15f + 0.12f * sin(sim.menuOrbitTime * 3.0f))
        GLES30.glUniform1f(en.loc("uMovePhase"), sim.menuOrbitTime * 2.2f)
        GLES30.glUniform1f(en.loc("uMoveSpeedNorm"), 0.45f)
        GLES30.glUniform1f(en.loc("uAttackRecoil"), max(0f, sin(sim.menuOrbitTime * 2.4f) - 0.72f) * 2.4f)
        GLES30.glUniform1i(en.loc("uEnemyArchetype"), enemyArchetypeFor(sim.codexKind.id))
        GLES30.glUniform1i(en.loc("uStatusFlags"), 0)
        when (sim.codexKind.id) {
            EnemyKind.SQUID.id -> {
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.20f, 0.17f, 0.18f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.62f, 0.26f, 0.24f)
                lib.squid.draw()
            }
            EnemyKind.SPIDER.id -> {
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.34f, 0.29f, 0.24f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.66f, 0.22f, 0.18f)
                lib.spider.draw()
            }
            EnemyKind.ORACLE.id -> {
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.24f, 0.21f, 0.18f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.64f, 0.44f, 0.30f)
                lib.oracle.draw()
            }
            EnemyKind.CULTIST.id -> {
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.38f, 0.33f, 0.26f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.66f, 0.50f, 0.36f)
                lib.cultist.draw()
            }
            EnemyKind.WRAITH.id -> {
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.16f, 0.18f, 0.20f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.46f, 0.62f, 0.68f)
                lib.wraith.draw()
            }
            EnemyKind.JUGGERNAUT.id -> {
                Matrix.scaleM(modelM, 0, 0.85f, 0.85f, 0.85f)
                GLES30.glUniformMatrix4fv(en.loc("uModel"), 1, false, modelM, 0)
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.22f, 0.16f, 0.13f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.72f, 0.38f, 0.20f)
                lib.juggernaut.draw()
            }
            EnemyKind.LEECH.id -> {
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.28f, 0.11f, 0.11f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.76f, 0.18f, 0.18f)
                lib.leech.draw()
            }
            EnemyKind.SERAPH.id -> {
                Matrix.scaleM(modelM, 0, 0.85f, 0.85f, 0.85f)
                GLES30.glUniformMatrix4fv(en.loc("uModel"), 1, false, modelM, 0)
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.34f, 0.28f, 0.20f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.78f, 0.56f, 0.26f)
                lib.seraph.draw()
            }
            EnemyKind.SENTINEL.id -> {
                Matrix.scaleM(modelM, 0, 0.9f, 0.9f, 0.9f)
                GLES30.glUniformMatrix4fv(en.loc("uModel"), 1, false, modelM, 0)
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.20f, 0.17f, 0.15f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.68f, 0.38f, 0.20f)
                lib.sentinel.draw()
            }
            EnemyKind.HERALD.id -> {
                Matrix.scaleM(modelM, 0, 0.65f, 0.65f, 0.65f)
                GLES30.glUniformMatrix4fv(en.loc("uModel"), 1, false, modelM, 0)
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.28f, 0.17f, 0.12f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.86f, 0.42f, 0.16f)
                lib.herald.draw()
            }
            EnemyKind.MATRIARCH.id -> {
                Matrix.scaleM(modelM, 0, 0.60f, 0.60f, 0.60f)
                GLES30.glUniformMatrix4fv(en.loc("uModel"), 1, false, modelM, 0)
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.30f, 0.16f, 0.15f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.84f, 0.20f, 0.24f)
                lib.matriarch.draw()
            }
            EnemyKind.INQUISITOR.id -> {
                Matrix.scaleM(modelM, 0, 0.68f, 0.68f, 0.68f)
                GLES30.glUniformMatrix4fv(en.loc("uModel"), 1, false, modelM, 0)
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.28f, 0.24f, 0.22f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.68f, 0.42f, 0.58f)
                lib.inquisitor.draw()
            }
            EnemyKind.SAPPER.id -> {
                Matrix.scaleM(modelM, 0, 0.72f, 0.72f, 0.72f)
                GLES30.glUniformMatrix4fv(en.loc("uModel"), 1, false, modelM, 0)
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.19f, 0.19f, 0.18f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.58f, 0.60f, 0.62f)
                lib.sapper.draw()
            }
            EnemyKind.MORTAR.id -> {
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.24f, 0.19f, 0.14f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.78f, 0.44f, 0.18f)
                lib.mortar.draw()
            }
            EnemyKind.RIFTWEAVER.id -> {
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.18f, 0.16f, 0.20f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.54f, 0.34f, 0.66f)
                lib.riftweaver.draw()
            }
            EnemyKind.HARPOONER.id -> {
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.22f, 0.20f, 0.19f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.50f, 0.60f, 0.64f)
                lib.harpooner.draw()
            }
            EnemyKind.GATEKEEPER.id -> {
                Matrix.scaleM(modelM, 0, 0.58f, 0.58f, 0.58f)
                GLES30.glUniformMatrix4fv(en.loc("uModel"), 1, false, modelM, 0)
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.16f, 0.18f, 0.19f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.42f, 0.68f, 0.76f)
                lib.gatekeeper.draw()
            }
            EnemyKind.CINDER_MITE.id -> {
                Matrix.scaleM(modelM, 0, 0.95f, 0.95f, 0.95f)
                GLES30.glUniformMatrix4fv(en.loc("uModel"), 1, false, modelM, 0)
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.26f, 0.13f, 0.10f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.96f, 0.40f, 0.14f)
                lib.cinderMite.draw()
            }
            EnemyKind.ASH_MARKSMAN.id -> {
                Matrix.scaleM(modelM, 0, 0.85f, 0.85f, 0.85f)
                GLES30.glUniformMatrix4fv(en.loc("uModel"), 1, false, modelM, 0)
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.30f, 0.27f, 0.25f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.46f, 0.78f, 0.92f)
                lib.ashMarksman.draw()
            }
            EnemyKind.IRON_PHALANX.id -> {
                Matrix.scaleM(modelM, 0, 0.76f, 0.76f, 0.76f)
                GLES30.glUniformMatrix4fv(en.loc("uModel"), 1, false, modelM, 0)
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.21f, 0.20f, 0.22f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.82f, 0.66f, 0.34f)
                lib.ironPhalanx.draw()
            }
            EnemyKind.PLAGUE_CENSER.id -> {
                Matrix.scaleM(modelM, 0, 0.82f, 0.82f, 0.82f)
                GLES30.glUniformMatrix4fv(en.loc("uModel"), 1, false, modelM, 0)
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.20f, 0.23f, 0.18f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.52f, 0.88f, 0.40f)
                lib.plagueCenser.draw()
            }
            EnemyKind.EXECUTIONER.id -> {
                Matrix.scaleM(modelM, 0, 0.62f, 0.62f, 0.62f)
                GLES30.glUniformMatrix4fv(en.loc("uModel"), 1, false, modelM, 0)
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.22f, 0.11f, 0.12f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.94f, 0.18f, 0.26f)
                lib.executioner.draw()
            }
            else -> {
                Matrix.scaleM(modelM, 0, 0.55f, 0.55f, 0.55f)
                GLES30.glUniformMatrix4fv(en.loc("uModel"), 1, false, modelM, 0)
                GLES30.glUniform3f(en.loc("uBaseColor"), 0.22f, 0.14f, 0.13f)
                GLES30.glUniform3f(en.loc("uRimColor"), 0.86f, 0.56f, 0.22f)
                lib.archon.draw()
            }
        }
    }

    private fun computePerspectiveVerticalFov(baseHorizFovDeg: Float, boostDeg: Float, aspect: Float): Float {
        val boost = boostDeg.coerceIn(0f, 18f)
        return if (aspect >= 1.0f) {
            val targetHFov = (baseHorizFovDeg + boost).coerceIn(85f, 132f)
            val halfH = Math.toRadians(targetHFov * 0.5)
            val vFovRad = 2.0 * atan(tan(halfH) / aspect.toDouble())
            Math.toDegrees(vFovRad).toFloat().coerceIn(58f, 102f)
        } else {
            val norm = ((baseHorizFovDeg - 85f) / 35f).coerceIn(0f, 1f)
            (95f + norm * 16f + boost * 0.5f).coerceIn(90f, 115f)
        }
    }

    private fun rebuildRenderTargets() {
        deleteFbos()
        appliedResScale = dynamicResScale
        val scale = if (currentAutoRes) currentPreset.autoScale * dynamicResScale else 1.0f
        var rw = (screenW * scale).toInt().coerceAtLeast(320)
        var rh = (screenH * scale).toInt().coerceAtLeast(240)
        // Smart fill-rate cap for smooth FPS on dense displays & streaming emulator
        val maxLongSide = if (currentAutoRes) 960 else 1280
        val longSide = max(rw, rh)
        if (longSide > maxLongSide) {
            val down = maxLongSide.toFloat() / longSide.toFloat()
            rw = (rw * down).toInt().coerceAtLeast(320)
            rh = (rh * down).toInt().coerceAtLeast(240)
        }
        renderW = rw
        renderH = rh

        val internalFmt = if (hasFloatBuffer) GLES30.GL_RGBA16F else GLES30.GL_RGBA8
        val type = if (hasFloatBuffer) GLES30.GL_HALF_FLOAT else GLES30.GL_UNSIGNED_BYTE

        // Scene HDR FBO (with automatic RGBA8 fallback if driver rejects RGBA16F)
        if (!allocateHdrAndBloom(internalFmt, type)) {
            hasFloatBuffer = false
            deleteFbos()
            allocateHdrAndBloom(GLES30.GL_RGBA8, GLES30.GL_UNSIGNED_BYTE)
        }

        // Shadow Depth FBO sized dynamically for current mode (idle menu 512px vs gameplay full preset)
        val initialPlan = RenderPassPolicy.compute(
            mode = sim.mode,
            preset = currentPreset,
            autoResolution = currentAutoRes,
            maxBloomMips = maxBloomMips,
            chromaticEnabled = sim.settings.chromaticAberrationEnabled,
            hasActiveDistortion = false,
            userFpsCap = sim.settings.fpsCap
        )
        ensureShadowTarget(initialPlan.shadowSize)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    private fun ensureShadowTarget(desiredSize: Int) {
        if (shadowFbo != 0) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(shadowFbo), 0)
            shadowFbo = 0
        }
        if (shadowTex != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(shadowTex), 0)
            shadowTex = 0
        }
        activeShadowSize = desiredSize.coerceAtLeast(0)
        if (activeShadowSize > 0) {
            val sf = IntArray(1)
            val st = IntArray(1)
            GLES30.glGenFramebuffers(1, sf, 0)
            GLES30.glGenTextures(1, st, 0)
            shadowFbo = sf[0]; shadowTex = st[0]
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowTex)
            GLES30.glTexImage2D(
                GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24,
                activeShadowSize, activeShadowSize, 0,
                GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null
            )
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, shadowTex, 0)
            GLES30.glDrawBuffers(1, intArrayOf(GLES30.GL_NONE), 0)
            if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) != GLES30.GL_FRAMEBUFFER_COMPLETE) {
                GLES30.glDeleteFramebuffers(1, intArrayOf(shadowFbo), 0)
                GLES30.glDeleteTextures(1, intArrayOf(shadowTex), 0)
                shadowFbo = 0
                shadowTex = 0
                activeShadowSize = 0
            }
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    private fun allocateHdrAndBloom(internalFmt: Int, type: Int): Boolean {
        val totalMips = maxBloomMips + (maxBloomMips - 1) // 5 down + 4 up = 9
        val totalFbos = 2 + totalMips // sceneFbo + caFbo + bloom mips
        val fbos = IntArray(totalFbos)
        val texs = IntArray(totalFbos)
        GLES30.glGenFramebuffers(totalFbos, fbos, 0)
        GLES30.glGenTextures(totalFbos, texs, 0)

        sceneFbo = fbos[0]
        sceneColorTex = texs[0]
        caFbo = fbos[1]
        caTex = texs[1]

        // Assign Bloom FBOs/Textures upfront so deleteFbos() always frees all handles cleanly on fallback
        var cursor = 2
        for (k in 0 until maxBloomMips) {
            bloomDownFbos[k] = fbos[cursor]
            bloomDownTexs[k] = texs[cursor]
            cursor++
        }
        for (k in 0 until (maxBloomMips - 1)) {
            bloomUpFbos[k] = fbos[cursor]
            bloomUpTexs[k] = texs[cursor]
            cursor++
        }

        // Scene HDR Color + Depth
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneColorTex)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, internalFmt, renderW, renderH, 0, GLES30.GL_RGBA, type, null)
        setupLinearClamp()

        val rbos = IntArray(1)
        GLES30.glGenRenderbuffers(1, rbos, 0)
        sceneDepthRbo = rbos[0]
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, sceneDepthRbo)
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT24, renderW, renderH)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneFbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, sceneColorTex, 0)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_RENDERBUFFER, sceneDepthRbo)
        if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) != GLES30.GL_FRAMEBUFFER_COMPLETE) {
            return false
        }

        // Chromatic Aberration & Impact HDR Intermediate Target
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, caTex)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, internalFmt, renderW, renderH, 0, GLES30.GL_RGBA, type, null)
        setupLinearClamp()
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, caFbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, caTex, 0)
        if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) != GLES30.GL_FRAMEBUFFER_COMPLETE) {
            return false
        }

        // Dual-Kawase Mip Pyramid (1/2 -> 1/4 -> 1/8 -> 1/16 -> 1/32)
        var mw = (renderW / 2).coerceAtLeast(16)
        var mh = (renderH / 2).coerceAtLeast(16)
        for (k in 0 until maxBloomMips) {
            bloomMipW[k] = mw
            bloomMipH[k] = mh
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomDownTexs[k])
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, internalFmt, mw, mh, 0, GLES30.GL_RGBA, type, null)
            setupLinearClamp()
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomDownFbos[k])
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, bloomDownTexs[k], 0)
            if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) != GLES30.GL_FRAMEBUFFER_COMPLETE) {
                return false
            }

            if (k < maxBloomMips - 1) {
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomUpTexs[k])
                GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, internalFmt, mw, mh, 0, GLES30.GL_RGBA, type, null)
                setupLinearClamp()
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomUpFbos[k])
                GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, bloomUpTexs[k], 0)
                if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) != GLES30.GL_FRAMEBUFFER_COMPLETE) {
                    return false
                }
            }
            mw = (mw / 2).coerceAtLeast(8)
            mh = (mh / 2).coerceAtLeast(8)
        }
        return true
    }

    private fun setupLinearClamp() {
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
    }

    private fun deleteFbos() {
        val fbos = buildList {
            if (sceneFbo != 0) add(sceneFbo)
            if (caFbo != 0) add(caFbo)
            if (shadowFbo != 0) add(shadowFbo)
            bloomDownFbos.forEach { if (it != 0) add(it) }
            bloomUpFbos.forEach { if (it != 0) add(it) }
        }.toIntArray()
        if (fbos.isNotEmpty()) GLES30.glDeleteFramebuffers(fbos.size, fbos, 0)

        val texs = buildList {
            if (sceneColorTex != 0) add(sceneColorTex)
            if (caTex != 0) add(caTex)
            if (shadowTex != 0) add(shadowTex)
            bloomDownTexs.forEach { if (it != 0) add(it) }
            bloomUpTexs.forEach { if (it != 0) add(it) }
        }.toIntArray()
        if (texs.isNotEmpty()) GLES30.glDeleteTextures(texs.size, texs, 0)

        if (sceneDepthRbo != 0) GLES30.glDeleteRenderbuffers(1, intArrayOf(sceneDepthRbo), 0)
        sceneFbo = 0; caFbo = 0; shadowFbo = 0
        sceneColorTex = 0; caTex = 0; shadowTex = 0; sceneDepthRbo = 0
        bloomDownFbos.fill(0); bloomDownTexs.fill(0)
        bloomUpFbos.fill(0); bloomUpTexs.fill(0)
    }

    private fun lerp3(a: Float, b: Float, c: Float, t: Float): Float =
        if (t < 0.5f) a + (b - a) * (t * 2f) else b + (c - b) * ((t - 0.5f) * 2f)

    override fun release() {
        deleteFbos()
        meshes?.release()
        meshes = null
        textures?.release()
        textures = null
        listOf(
            progShadow, progSky, progFloor, progArena, progEnemy, progWeapon,
            progEmissive, progShaft, progBloomDown, progBloomUp, progChromatic, progComposite
        ).forEach { it?.release() }
        progShadow = null; progSky = null; progFloor = null; progArena = null
        progEnemy = null; progWeapon = null; progEmissive = null; progShaft = null
        progBloomDown = null; progBloomUp = null; progChromatic = null; progComposite = null
        programInitStep = 0
    }
}
