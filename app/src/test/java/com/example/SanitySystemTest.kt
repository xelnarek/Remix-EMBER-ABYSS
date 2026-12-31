package com.example

import com.example.ember.audio.AudioEngine3D
import com.example.ember.game.GameSimulation
import com.example.ember.model.EnemyKind
import com.example.ember.model.GameSettings
import com.example.ember.model.PsycheResolve
import com.example.ember.model.WeaponDef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SanitySystemTest {

    private fun newSim(customAudio: AudioEngine3D = AudioEngine3D()): GameSimulation {
        val sim = GameSimulation(audio = customAudio, onRunFinished = {})
        sim.settings = GameSettings(
            selectedWeaponId = WeaponDef.RELIC_RIFLE.id,
            autoFire = false,
            simpleMobileControls = false
        )
        sim.startRun(instant = true)
        return sim
    }

    @Test
    fun sanityDrainsOverTimeAndRecoversFromBellAndKills() {
        val sim = newSim()
        assertEquals(100f, sim.sanity, 0.01f)
        assertEquals(PsycheResolve.LUCID, sim.psycheResolve)

        // Advance simulation by 3 seconds to observe passive dread drain
        for (i in 0 until 180) {
            sim.step(1f / 60f)
        }
        assertTrue("Sanity should drain gradually during combat (sanity=${sim.sanity})", sim.sanity < 99f)

        val drainedBeforeBell = sim.sanity
        sim.adjustSanity(-35f)
        val afterDrop = sim.sanity
        sim.bellCharge = 1f
        sim.input.bellPressed = true
        sim.step(1f / 60f)
        assertTrue(
            "Cathedral Bell should restore sanity (before=$afterDrop, after=${sim.sanity})",
            sim.sanity > afterDrop + 10f
        )
        assertTrue(drainedBeforeBell > afterDrop)
    }

    @Test
    fun resolveTestTriggersAtLowSanityAndPurifiesAtHighSanity() {
        val sim = newSim()
        sim.adjustSanity(-76f) // sanity -> 24f <= 25f threshold
        sim.step(1f / 60f)

        assertTrue(
            "Resolve test at <=25% sanity must trigger Affliction or Virtue (got ${sim.psycheResolve})",
            sim.psycheResolve.isAffliction || sim.psycheResolve.isVirtue
        )

        if (sim.psycheResolve.isAffliction) {
            sim.adjustSanity(80f) // >= 75f purification threshold
            sim.step(1f / 60f)
            assertEquals(PsycheResolve.LUCID, sim.psycheResolve)
        }
    }

    @Test
    fun whispersAndPhantomsAppearAtLowSanityAndBanishCleanly() {
        val sim = newSim()
        sim.adjustSanity(-62f) // drop to 38f (below 55f phantom & 62f whisper thresholds, above 25f resolve test)
        var sawPhantom = false
        for (i in 0 until 320) {
            // Keep sanity in the 32..45 range so passive drain doesn't trip the 25% Virtue/Affliction roll
            if (sim.sanity < 32f) sim.adjustSanity(8f)
            sim.step(1f / 60f)
            if (sim.activePhantomCount > 0 || sim.phActive.any { it }) {
                sawPhantom = true
            }
        }

        val snap = sim.buildSnapshot(fpsEstimate = 60, hdrActive = true)
        assertTrue(
            "Madness intensity should elevate noticeably at low sanity (${snap.madnessIntensity})",
            snap.madnessIntensity > 0.20f
        )
        assertTrue(
            "Whispers should trigger at low sanity (whisperText='${snap.whisperText}')",
            snap.whisperText.isNotEmpty()
        )
        assertTrue(
            "Phantom hallucinations should spawn at low sanity (active=${snap.activePhantomCount}, saw=$sawPhantom)",
            sawPhantom || snap.activePhantomCount > 0 || sim.phActive.any { it }
        )

        // Verify shooting a phantom dispels it cleanly without inflating enemy kill count
        val killsBefore = sim.kills
        sim.phActive[0] = true
        sim.phKind[0] = EnemyKind.CULTIST.id
        sim.phX[0] = sim.px
        sim.phY[0] = sim.py + 1.25f
        sim.phZ[0] = sim.pz - 3.5f
        sim.phLife[0] = 3.0f
        sim.phMaxLife[0] = 3.0f

        sim.pActive[0] = true
        sim.pFriendly[0] = true
        sim.pX[0] = sim.px
        sim.pY[0] = sim.py + 1.25f
        sim.pZ[0] = sim.pz - 1.0f
        sim.pVx[0] = 0f
        sim.pVy[0] = 0f
        sim.pVz[0] = -80f
        sim.pLife[0] = 1.0f
        sim.pDmg[0] = 40f
        sim.pPierce[0] = 0
        sim.pRadius[0] = 0.35f
        sim.pLastHit[0] = -1

        sim.step(1f / 60f)
        assertTrue("Shooting a phantom hallucination triggers dissolution", sim.phDissolving[0] || !sim.phActive[0])
        for (k in 0 until 15) sim.step(1f / 60f)
        assertFalse("Shooting a phantom hallucination must dispel slot 0", sim.phActive[0])
        assertEquals("Dispelling a hallucination must not inflate real kills", killsBefore, sim.kills)

        // Cathedral Bell banishes remaining phantoms and clears phantomPulse
        sim.phActive[1] = true
        sim.phX[1] = sim.px + 4f
        sim.phY[1] = sim.py + 1.4f
        sim.phZ[1] = sim.pz - 4f
        sim.phLife[1] = 3.0f
        sim.bellCharge = 1f
        sim.input.bellPressed = true
        sim.step(1f / 60f)

        assertTrue("Cathedral Bell must banish all phantom hallucinations", sim.phActive.none { it })
        assertEquals(0, sim.activePhantomCount)
    }

    @Test
    fun phantomReachingPlayerTriggersPulseWithoutShieldDamage() {
        val sim = newSim()
        val initialShield = sim.shield
        sim.invulnTimer = 0f
        sim.adjustSanity(-60f)

        sim.phActive[0] = true
        sim.phKind[0] = EnemyKind.WRAITH.id
        sim.phX[0] = sim.px
        sim.phY[0] = sim.py + 1.3f
        sim.phZ[0] = sim.pz - 1.2f
        sim.phLife[0] = 3.0f
        sim.phMaxLife[0] = 3.0f

        sim.step(1f / 60f)

        assertFalse("Phantom dissolving at close range should deactivate", sim.phActive[0])
        assertTrue("Close phantom contact should trigger phantomPulse", sim.phantomPulse > 0.4f)
        assertEquals("Hallucination contact must never deal physical shield damage", initialShield, sim.shield, 0.01f)
    }

    @Test
    fun damageTriggersDirectionalBloodSplattersAndVignetteBias() {
        val sim = newSim()
        sim.yaw = 0f
        sim.invulnTimer = 0f
        sim.maxShield = 5f
        sim.shield = 5f
        sim.eActive.fill(false)

        // Enemy hitting player cleanly from the right (+X)
        sim.eActive[0] = true
        sim.eKind[0] = EnemyKind.CULTIST.id
        sim.eX[0] = sim.px + 0.55f
        sim.eZ[0] = sim.pz
        sim.eY[0] = sim.py + 1.1f
        sim.eHp[0] = 200f
        sim.eMaxHp[0] = 200f
        sim.eDissolve[0] = 0f

        sim.step(1f / 60f)

        val snap = sim.buildSnapshot(fpsEstimate = 60, hdrActive = true)
        assertTrue("Damage must elevate bloodVignetteIntensity (${snap.bloodVignetteIntensity})", snap.bloodVignetteIntensity > 0.7f)
        assertTrue("Right-side hit must bias vignette right (+X): ${snap.damageBiasX}", snap.damageBiasX > 0.35f)
        assertTrue("Damage must spawn multiple blood splatters (count=${snap.bloodSplatters.size})", snap.bloodSplatters.size >= 4)
        assertTrue("Physical damage splatters must use blood-crimson rather than madness tint", snap.bloodSplatters.none { it.isMadnessTint })
        val avgX = snap.bloodSplatters.map { it.xNorm }.average().toFloat()
        assertTrue("Right-side hit splatters should cluster toward right half of screen (avgX=$avgX)", avgX > 0.52f)

        val firstY = sim.bsY[0]
        sim.eActive[0] = false
        for (k in 0 until 30) {
            sim.step(1f / 60f)
        }
        assertTrue("Blood splatters should drip slightly downward over time", sim.bsY[0] > firstY)

        for (k in 0 until 210) {
            sim.step(1f / 60f)
        }
        val calmSnap = sim.buildSnapshot(fpsEstimate = 60, hdrActive = true)
        assertTrue("Expired blood splatters should clear cleanly", calmSnap.bloodSplatters.isEmpty())
        assertTrue("Blood vignette should subside when healthy", calmSnap.bloodVignetteIntensity < 0.15f)
    }

    @Test
    fun madnessAndPhantomSurgeDriveMadnessVignetteAndInkSplatters() {
        val sim = newSim()
        sim.invulnTimer = 0f
        sim.adjustSanity(-70f) // sanity -> 30f

        sim.phActive[0] = true
        sim.phKind[0] = EnemyKind.WRAITH.id
        sim.phX[0] = sim.px + 0.8f
        sim.phY[0] = sim.py + 1.3f
        sim.phZ[0] = sim.pz - 1.0f
        sim.phLife[0] = 3.0f
        sim.phMaxLife[0] = 3.0f

        for (k in 0 until 8) {
            sim.step(1f / 60f)
        }

        val surgeSnap = sim.buildSnapshot(fpsEstimate = 60, hdrActive = true)
        assertTrue("Phantom surge must spike blood/madness vignette (${surgeSnap.bloodVignetteIntensity})", surgeSnap.bloodVignetteIntensity > 0.45f)
        assertTrue("Phantom surge must spawn madness-tinted edge splatters", surgeSnap.bloodSplatters.any { it.isMadnessTint })

        for (k in 0 until 75) {
            if (sim.sanity < 27f) sim.adjustSanity(3f)
            sim.step(1f / 60f)
        }
        val sustainedSnap = sim.buildSnapshot(fpsEstimate = 60, hdrActive = true)
        assertTrue("Sustained low sanity must maintain elevated vignette border (${sustainedSnap.bloodVignetteIntensity})", sustainedSnap.bloodVignetteIntensity > 0.22f)
    }

    @Test
    fun sanityDropTriggersDynamicWhispersEchoesAndParanoiaStingers() {
        val audio = AudioEngine3D()
        val sim = newSim(customAudio = audio)

        assertEquals("No whispers at full sanity", 0, audio.whisperTriggerCount)
        assertEquals("No dread echoes at full sanity", 0, audio.dreadEchoTriggerCount)
        assertEquals("No paranoia stingers at full sanity", 0, audio.paranoiaStingerTriggerCount)

        // Drop sanity to 40% (Uneasy / Disturbed)
        sim.adjustSanity(-60f)
        for (i in 0 until 350) {
            if (sim.sanity < 32f) sim.adjustSanity(8f)
            sim.step(1f / 60f)
        }

        assertTrue("Whispers should trigger at low sanity (count=${audio.whisperTriggerCount})", audio.whisperTriggerCount > 0)
        assertTrue("Dread echoes should trigger at low sanity (count=${audio.dreadEchoTriggerCount})", audio.dreadEchoTriggerCount > 0)

        // Sudden severe sanity loss should trigger paranoia stinger
        val prevStingers = audio.paranoiaStingerTriggerCount
        sim.adjustSanity(-15f)
        assertTrue("Sharp sanity drop must fire a paranoia stinger", audio.paranoiaStingerTriggerCount > prevStingers)

        // Cathedral Bell should quell active whisper timers
        val echoesBeforeBell = audio.dreadEchoTriggerCount
        sim.bellCharge = 1f
        sim.input.bellPressed = true
        sim.step(1f / 60f)
        val snap = sim.buildSnapshot(fpsEstimate = 60, hdrActive = true)
        assertTrue("Bell must ring cleanly and silence immediate whisper timer", snap.whisperAlpha < 0.8f)
    }

    @Test
    fun phantomSpawnAndContactTriggerStereoEchoesAndStingers() {
        val audio = AudioEngine3D()
        val sim = newSim(customAudio = audio)

        // Force phantom spawn
        sim.adjustSanity(-60f)
        val echoesBefore = audio.dreadEchoTriggerCount
        sim.eActive.fill(false)

        // Step simulation to allow phantom spawn timer (~3.8s) to elapse
        for (k in 0 until 240) {
            if (sim.sanity < 32f) sim.adjustSanity(8f)
            sim.step(1f / 60f)
            if (audio.dreadEchoTriggerCount > echoesBefore) break
        }
        assertTrue("Spawning phantom hallucinations must trigger ambient dread echoes", audio.dreadEchoTriggerCount > echoesBefore)

        // Phantom close contact must trigger paranoia stinger and whisper
        val stingersBefore = audio.paranoiaStingerTriggerCount
        sim.phActive[0] = true
        sim.phKind[0] = EnemyKind.WRAITH.id
        sim.phX[0] = sim.px
        sim.phY[0] = sim.py + 1.2f
        sim.phZ[0] = sim.pz - 1.2f // < 2.2m close contact threshold
        sim.phLife[0] = 3.0f
        sim.phMaxLife[0] = 3.0f

        sim.step(1f / 60f)

        assertTrue("Close phantom contact should trigger paranoia stinger", audio.paranoiaStingerTriggerCount > stingersBefore)
    }

    @Test
    fun directGazeDissolvesPhantomAndGrantsSanityRelief() {
        val sim = newSim()
        sim.adjustSanity(-60f)
        val initialSanity = sim.sanity
        sim.yaw = 0f
        sim.pitch = 0f
        sim.camPitch = 0f

        // Place phantom directly in front of camera at 8 meters
        sim.phActive[0] = true
        sim.phKind[0] = EnemyKind.ARCHON.id
        sim.phX[0] = sim.px
        sim.phY[0] = sim.py + 1.35f
        sim.phZ[0] = sim.pz - 8.0f
        sim.phLife[0] = 3.0f
        sim.phMaxLife[0] = 3.0f
        sim.phDissolving[0] = false
        sim.phDissolveProg[0] = 0f

        sim.step(1f / 60f)

        assertTrue("Direct eye contact must trigger phantom dissolution", sim.phDissolving[0])
        assertTrue("Dispelling phantom with direct gaze grants sanity relief", sim.sanity > initialSanity)

        // Advance simulation ~0.25s for dissolve to complete
        for (i in 0 until 18) {
            sim.step(1f / 60f)
        }
        assertFalse("Completed dissolution must clear phantom active flag", sim.phActive[0])
        assertFalse("Completed dissolution must clear dissolving state", sim.phDissolving[0])
    }

    @Test
    fun shootingPhantomTriggersDissolveAndRelief() {
        val sim = newSim()
        sim.adjustSanity(-60f)
        val initialSanity = sim.sanity
        sim.yaw = 0.85f // Look away from phantom so gaze doesn't trigger
        sim.camPitch = 0f

        // Place phantom at -Z
        sim.phActive[0] = true
        sim.phKind[0] = EnemyKind.MATRIARCH.id
        sim.phX[0] = sim.px
        sim.phY[0] = sim.py + 1.25f
        sim.phZ[0] = sim.pz - 4.5f
        sim.phLife[0] = 3.0f
        sim.phMaxLife[0] = 3.0f
        sim.phDissolving[0] = false
        sim.phDissolveProg[0] = 0f

        // Fire projectile towards phantom
        sim.pActive[0] = true
        sim.pFriendly[0] = true
        sim.pX[0] = sim.px
        sim.pY[0] = sim.py + 1.25f
        sim.pZ[0] = sim.pz - 2.0f
        sim.pVx[0] = 0f
        sim.pVy[0] = 0f
        sim.pVz[0] = -80f
        sim.pLife[0] = 1.0f
        sim.pDmg[0] = 40f
        sim.pPierce[0] = 0
        sim.pRadius[0] = 0.35f
        sim.pLastHit[0] = -1

        sim.step(1f / 60f)

        assertTrue("Shooting phantom must trigger dissolution state", sim.phDissolving[0])
        assertTrue("Shooting phantom grants sanity relief", sim.sanity > initialSanity)
    }
}
