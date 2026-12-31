package com.example

import com.example.ember.audio.AudioEngine3D
import com.example.ember.game.GameSimulation
import com.example.ember.model.EnemyKind
import com.example.ember.model.GameMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BossIntroSimulationTest {

    @Test
    fun `first main boss and mini boss spawns trigger full intro with expected metadata`() {
        val sim = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        sim.startRun(instant = true)
        assertEquals(GameMode.PLAYING, sim.mode)

        // First Archon spawn triggers 3.2s main boss intro
        sim.spawnMainBoss(EnemyKind.ARCHON)
        assertEquals(GameMode.CUTSCENE_BOSS, sim.mode)
        assertEquals(EnemyKind.ARCHON, sim.bossCutsceneKind)
        assertEquals(GameSimulation.BOSS_CUTSCENE_DURATION, sim.bossCutsceneDuration, 0.001f)
        val archonSnap = sim.buildSnapshot(fpsEstimate = 60, hdrActive = false)
        assertEquals("ARCHON ZAĆMIENIA", archonSnap.cutsceneTitle)
        assertTrue(archonSnap.cutsceneClassification.startsWith("BOSS GŁÓWNY"))
        assertTrue(!archonSnap.cutsceneIsMiniBoss)
        assertTrue(archonSnap.bossName.contains("ARCHON"))

        // Skip returns cleanly with grace invulnerability
        sim.skipCutscene()
        assertEquals(GameMode.PLAYING, sim.mode)
        assertTrue(sim.invulnTimer >= 0.99f)

        // First Gatekeeper spawn also triggers main boss intro with dynamic boss bar name
        sim.spawnMainBoss(EnemyKind.GATEKEEPER)
        assertEquals(GameMode.CUTSCENE_BOSS, sim.mode)
        assertEquals(EnemyKind.GATEKEEPER, sim.bossCutsceneKind)
        val gateSnap = sim.buildSnapshot(fpsEstimate = 60, hdrActive = false)
        assertEquals("ODŹWIERNY PROGU", gateSnap.cutsceneTitle)
        assertTrue(gateSnap.bossName.contains("ODŹWIERNY"))
        sim.skipCutscene()

        // First Herald mini-boss spawn triggers 2.3s mini-boss intro
        assertNotNull(sim.spawnMiniBoss(EnemyKind.HERALD))
        assertEquals(GameMode.CUTSCENE_BOSS, sim.mode)
        assertEquals(EnemyKind.HERALD, sim.bossCutsceneKind)
        assertEquals(GameSimulation.MINIBOSS_CUTSCENE_DURATION, sim.bossCutsceneDuration, 0.001f)
        val heraldSnap = sim.buildSnapshot(fpsEstimate = 60, hdrActive = false)
        assertEquals("HEROLD POPIOŁU", heraldSnap.cutsceneTitle)
        assertTrue(heraldSnap.cutsceneIsMiniBoss)
        assertTrue(heraldSnap.cutsceneClassification.startsWith("MINI-BOSS"))
    }

    @Test
    fun `repeat spawn of same boss type skips cutscene until next run`() {
        val sim = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        sim.startRun(instant = true)

        sim.spawnMiniBoss(EnemyKind.MATRIARCH)
        assertEquals(GameMode.CUTSCENE_BOSS, sim.mode)
        sim.skipCutscene()
        assertEquals(GameMode.PLAYING, sim.mode)

        // Second Matriarch in the same run uses fast non-blocking cue
        sim.spawnMiniBoss(EnemyKind.MATRIARCH)
        assertEquals(GameMode.PLAYING, sim.mode)

        // Starting a fresh run resets seen boss intros
        sim.startRun(instant = true)
        sim.spawnMiniBoss(EnemyKind.MATRIARCH)
        assertEquals(GameMode.CUTSCENE_BOSS, sim.mode)
        assertEquals(EnemyKind.MATRIARCH, sim.bossCutsceneKind)
    }

    @Test
    fun `boss cutscene camera rises from low swoop into elevated orbit and auto-exits`() {
        val sim = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        sim.startRun(instant = true)
        sim.spawnMainBoss(EnemyKind.ARCHON)
        val startY = sim.camY

        // Advance midway through orbital hold (~65% of 3.2s)
        repeat(42) { sim.step(0.05f) }
        assertEquals(GameMode.CUTSCENE_BOSS, sim.mode)
        assertTrue("Expected camera to swoop upward from basalt level", sim.camY > startY + 1.5f)
        assertTrue("Expected telephoto FOV compression during sweep", sim.bossCutsceneFovOffset < -3f)

        // Advance past full duration -> returns cleanly to PLAYING with grace invulnerability
        repeat(35) { sim.step(0.05f) }
        assertEquals(GameMode.PLAYING, sim.mode)
        assertEquals(0f, sim.bossCutsceneFovOffset, 0.001f)
        assertTrue(sim.invulnTimer >= 0.99f)
    }
}
