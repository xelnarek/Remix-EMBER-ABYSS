package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ember.audio.AudioEngine3D
import com.example.ember.data.ProfileStore
import com.example.ember.game.GameSimulation
import com.example.ember.model.ArenaLayout
import com.example.ember.model.CampaignStage
import com.example.ember.model.FpsCap
import com.example.ember.model.GameMode
import com.example.ember.model.GameSettings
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
class CampaignAndArenaTest {

    private fun newSim(stage: CampaignStage = CampaignStage.ACT1_NAVE, endless: Boolean = false): GameSimulation {
        val sim = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        sim.settings = GameSettings(selectedStageId = stage.id, endlessMode = endless)
        sim.startRun(instant = true)
        return sim
    }

    @Test
    fun arenaDimensionsZonesAndElevationMatchSpecification() {
        assertEquals(42f, ArenaLayout.ARENA_RADIUS, 0.001f)
        assertEquals(ArenaLayout.DAIS_HEIGHT, ArenaLayout.groundHeightAt(0f, 0f), 0.05f)

        // Ramp slopes smoothly between dais edge and outer floor
        val midRampH = ArenaLayout.groundHeightAt(0f, (ArenaLayout.DAIS_RADIUS + ArenaLayout.RAMP_OUTER_RADIUS) * 0.5f)
        assertTrue("Ramp height should be between 0 and dais height, got $midRampH", midRampH > 0.1f && midRampH < ArenaLayout.DAIS_HEIGHT)

        // Solid cover obstacles exist and block collision points inside them
        assertTrue(ArenaLayout.obstacles.size >= 8)
        val firstObs = ArenaLayout.obstacles.first()
        val obsBaseY = ArenaLayout.groundHeightAt(firstObs.x, firstObs.z)
        assertTrue(ArenaLayout.isPointInsideObstacle(firstObs.x, firstObs.z, 0.2f))
        assertTrue(ArenaLayout.hitsSolidCover(firstObs.x, obsBaseY + 0.5f, firstObs.z, 0.2f))
        assertFalse(ArenaLayout.hitsSolidCover(firstObs.x, obsBaseY + firstObs.height + 5f, firstObs.z, 0.2f))
    }

    @Test
    fun campaignCatalogAndStageProgressionWork() {
        assertEquals(9, CampaignStage.entries.size)
        assertEquals(setOf(1, 2, 3), CampaignStage.entries.map { it.actNumber }.toSet())
        for (act in 1..3) {
            assertEquals(3, CampaignStage.entries.count { it.actNumber == act })
        }

        // Purge stage completes cleanly when targetKills is reached
        val purgeSim = newSim(CampaignStage.ACT1_NAVE)
        purgeSim.kills = CampaignStage.ACT1_NAVE.targetKills
        purgeSim.runTime = 10f
        purgeSim.step(1f / 30f)
        assertTrue("Stage should be cleared after meeting target kills", purgeSim.stageCleared)
        assertEquals(GameMode.PAUSED, purgeSim.mode)
        assertTrue("Stars should be in 1..3", purgeSim.stageStarsEarned in 1..3)
        assertTrue("Reward shards should exceed base reward", purgeSim.stageRewardShards > CampaignStage.ACT1_NAVE.shardReward)
    }

    @Test
    fun destructibleTotemsAdvanceTotemStage() {
        val sim = newSim(CampaignStage.ACT1_CRYPT)
        assertEquals(3, sim.buildSnapshot(60, false).totemsTotal)
        assertEquals(3, sim.buildSnapshot(60, false).totemsRemaining)

        sim.damageTotem(0, 9999f)
        assertFalse(sim.totemActive[0])
        assertEquals(2, sim.buildSnapshot(60, false).totemsRemaining)

        sim.damageTotem(1, 9999f)
        sim.damageTotem(2, 9999f)
        assertEquals(0, sim.buildSnapshot(60, false).totemsRemaining)
        assertEquals(1f, sim.currentStageProgress(), 0.001f)
    }

    @Test
    fun profileStorePersistsNewSettingsStageStarsAndWeapon9() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = ProfileStore(ctx)
        val initial = store.loadOrDetect()
        assertEquals(QualityPreset.ULTRA, initial.settings.quality)
        assertFalse(initial.settings.autoResolution)
        assertTrue(initial.settings.hdrEnabled)
        assertEquals(FpsCap.FPS_120, initial.settings.fpsCap)
        assertFalse(initial.settings.motionBlurEnabled)
        assertTrue(initial.settings.dofEnabled)

        val modified = initial.copy(
            settings = initial.settings.copy(
                selectedWeaponId = 9,
                selectedStageId = 2,
                fogDensity = 0.88f,
                enemyOutlineBoost = 0.42f,
                tutorialHints = false,
                endlessMode = true
            )
        )
        val cleared = store.recordStageClear(modified, CampaignStage.ACT1_NAVE, stars = 3, shardBonus = 25)
        val reloaded = store.loadOrDetect()

        assertEquals(9, reloaded.settings.selectedWeaponId)
        assertEquals(2, reloaded.settings.selectedStageId)
        assertEquals(0.88f, reloaded.settings.fogDensity, 0.01f)
        assertEquals(0.42f, reloaded.settings.enemyOutlineBoost, 0.01f)
        assertFalse(reloaded.settings.tutorialHints)
        assertTrue(reloaded.settings.endlessMode)
        assertEquals(3, reloaded.starsForStage(CampaignStage.ACT1_NAVE))
        assertTrue(reloaded.isStageUnlocked(CampaignStage.ACT1_CRYPT))
        assertEquals(cleared.ashShards, reloaded.ashShards)
    }
}
