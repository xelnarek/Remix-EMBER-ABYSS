package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ember.audio.AudioEngine3D
import com.example.ember.data.ProfileStore
import com.example.ember.game.GameSimulation
import com.example.ember.model.BossRushCatalog
import com.example.ember.model.ClassTalent
import com.example.ember.model.DailyChallengeGenerator
import com.example.ember.model.GameModeType
import com.example.ember.model.GameSettings
import com.example.ember.model.MetaUpgrade
import com.example.ember.model.PlayerClass
import com.example.ember.model.RunModifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ModesAndForgeProgressionTest {

    @Test
    fun dailyChallengeGeneratorIsDeterministicAndPicksTwoDistinctModifiers() {
        val a1 = DailyChallengeGenerator.forEpochDay(20_500L)
        val a2 = DailyChallengeGenerator.forEpochDay(20_500L)
        val b = DailyChallengeGenerator.forEpochDay(20_501L)

        assertEquals(a1, a2)
        assertEquals(2, a1.modifiers.size)
        assertNotEquals(a1.modifiers[0], a1.modifiers[1])
        assertNotEquals(a1.seed, b.seed)
    }

    @Test
    fun runModifierMultiplierAndGlassCannonSimEffectsWork() {
        val mult = RunModifier.totalShardMultiplier(
            GameModeType.BOSS_RUSH,
            setOf(RunModifier.GLASS_CANNON.name, RunModifier.BLOOD_ECLIPSE.name)
        )
        assertEquals(1.50f * 1.45f, mult, 0.01f)
        assertEquals(0f, RunModifier.totalShardMultiplier(GameModeType.TRAINING_FORGE, setOf(RunModifier.GLASS_CANNON.name)), 0.001f)

        val simNormal = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        simNormal.settings = GameSettings(gameModeType = GameModeType.ENDLESS, endlessMode = true)
        simNormal.startRun(instant = true)
        val baseDmg = simNormal.buildSnapshot(60, false).dmgMultEffective
        val baseMaxShield = simNormal.maxShield

        val simGlass = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        simGlass.settings = GameSettings(
            gameModeType = GameModeType.ENDLESS,
            endlessMode = true,
            activeRunModifiers = setOf(RunModifier.GLASS_CANNON.name)
        )
        simGlass.startRun(instant = true)

        assertTrue("Glass Cannon should boost damage multiplier", simGlass.buildSnapshot(60, false).dmgMultEffective > baseDmg * 1.28f)
        assertEquals((baseMaxShield - 1f).coerceAtLeast(1f), simGlass.maxShield, 0.01f)
    }

    @Test
    fun bossRushSpawnsInitialBossAndTrainingForgeProvidesFullChargesAndFastCooldowns() {
        val bossSim = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        bossSim.settings = GameSettings(gameModeType = GameModeType.BOSS_RUSH)
        bossSim.startRun(instant = true)
        for (i in 0 until 25) {
            bossSim.step(1f / 30f)
        }
        val bossSnap = bossSim.buildSnapshot(60, false)
        assertEquals(GameModeType.BOSS_RUSH, bossSnap.gameModeType)
        assertEquals(BossRushCatalog.bosses.size, bossSnap.bossRushTotal)
        assertTrue("Boss Rush should spawn initial boss after short delay", bossSnap.bossRushIndex >= 1)

        val forgeSim = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        forgeSim.settings = GameSettings(gameModeType = GameModeType.TRAINING_FORGE)
        forgeSim.startRun(instant = true)
        val forgeSnap = forgeSim.buildSnapshot(60, false)
        assertEquals(GameModeType.TRAINING_FORGE, forgeSnap.gameModeType)
        assertEquals(1f, forgeSnap.ultCharge, 0.01f)
        assertEquals(9, forgeSnap.rerollsRemaining)
        forgeSim.bellCharge = 0f
        forgeSim.step(0.5f)
        val forgeChargeAfter = forgeSim.bellCharge

        val normalSim = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        normalSim.settings = GameSettings(gameModeType = GameModeType.ENDLESS, endlessMode = true)
        normalSim.startRun(instant = true)
        normalSim.bellCharge = 0f
        normalSim.step(0.5f)
        assertTrue(
            "Training Forge should recharge cooldowns faster than standard mode",
            forgeChargeAfter > normalSim.bellCharge * 1.8f
        )
    }

    @Test
    fun profileStoreRespecTalentsMasteryGateAndEmber1RoundTrip() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = ProfileStore(ctx)
        var profile = store.loadOrDetect().copy(
            ashShards = 600,
            metaRanks = emptyMap(),
            unlockedClassTalents = emptySet(),
            equippedClassTalents = emptyMap(),
            classMastery = mapOf(PlayerClass.WANDERER.name to 9999)
        )

        profile = store.purchaseMetaUpgrade(profile, MetaUpgrade.EMBER_POWER).getOrThrow()
        profile = store.purchaseMetaUpgrade(profile, MetaUpgrade.RITUAL_HASTE).getOrThrow()
        val invested = MetaUpgrade.EMBER_POWER.baseCost + MetaUpgrade.RITUAL_HASTE.baseCost
        assertEquals(600 - invested, profile.ashShards)

        profile = store.respecMetaUpgrades(profile).getOrThrow()
        assertEquals(600, profile.ashShards)
        assertTrue("Respec should clear all meta ranks", profile.metaRanks.isEmpty())

        // Mastery-gated talent unlock and MAX_EQUIPPED_PER_CLASS = 2 limit
        profile = store.unlockClassTalent(profile, ClassTalent.WANDERER_EMBER_EDGE).getOrThrow()
        profile = store.unlockClassTalent(profile, ClassTalent.WANDERER_PILGRIM_STRIDE).getOrThrow()
        profile = store.unlockClassTalent(profile, ClassTalent.WANDERER_VESPERS).getOrThrow()

        val equipped = profile.equippedTalentsFor(PlayerClass.WANDERER)
        assertEquals(ClassTalent.MAX_EQUIPPED_PER_CLASS, equipped.size)
        assertFalse(
            "Third unlocked talent must not auto-exceed max 2 equipped",
            ClassTalent.WANDERER_VESPERS.name in equipped
        )
        assertTrue(
            "Equipping third talent while 2 are active must fail until one is unequipped",
            store.toggleEquipClassTalent(profile, ClassTalent.WANDERER_VESPERS).isFailure
        )

        // Unequip first, then equip third
        profile = store.toggleEquipClassTalent(profile, ClassTalent.WANDERER_EMBER_EDGE).getOrThrow()
        profile = store.toggleEquipClassTalent(profile, ClassTalent.WANDERER_VESPERS).getOrThrow()
        assertTrue(profile.isTalentEquipped(ClassTalent.WANDERER_VESPERS))

        // Daily & Boss Rush records + compactHud + EMBER1 round-trip
        profile = profile.copy(
            settings = profile.settings.copy(
                compactHud = false,
                gameModeType = GameModeType.BOSS_RUSH,
                activeRunModifiers = setOf(RunModifier.HASTE_HORDE.name)
            )
        )
        profile = store.recordDailyClear(profile, epochDay = 20_500L, score = 4200, bonusShards = 50)
        profile = store.recordBossRushClear(profile, clearTimeSec = 118.4f, bonusShards = 60)

        val exported = store.exportEmber1(profile)
        val imported = store.importEmber1(exported).getOrThrow()
        assertEquals(4200, imported.dailyBestScore)
        assertEquals(20_500L, imported.dailyCompletedDay)
        assertEquals(118.4f, imported.bossRushBestSec, 0.05f)
        assertEquals(GameModeType.BOSS_RUSH, imported.settings.gameModeType)
        assertFalse(imported.settings.compactHud)
        assertTrue(imported.isTalentEquipped(ClassTalent.WANDERER_VESPERS))
        assertTrue(RunModifier.HASTE_HORDE.name in imported.settings.activeRunModifiers)
    }

    @Test
    fun classTalentSimBoostAndEnemyAnimationArraysUpdate() {
        val simBase = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        simBase.settings = GameSettings(selectedClass = PlayerClass.WANDERER)
        simBase.startRun(instant = true)
        val baseDmg = simBase.buildSnapshot(60, false).dmgMultEffective

        val simTalented = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        simTalented.settings = GameSettings(selectedClass = PlayerClass.WANDERER)
        simTalented.equippedClassTalents = mapOf(
            PlayerClass.WANDERER.name to setOf(ClassTalent.WANDERER_EMBER_EDGE.name)
        )
        simTalented.startRun(instant = true)
        assertTrue(
            "Equipped Ember Edge talent should raise effective damage multiplier",
            simTalented.buildSnapshot(60, false).dmgMultEffective > baseDmg * 1.10f
        )

        // Advance simulation and verify enemy locomotion phase progresses cleanly
        for (tick in 0 until 20) {
            simTalented.step(1f / 30f)
        }
        var activeCount = 0
        var movedPhasePositive = false
        for (i in 0 until GameSimulation.MAX_ENEMIES) {
            if (simTalented.eActive[i]) {
                activeCount++
                if (simTalented.eMovePhase[i] > 0f) movedPhasePositive = true
            }
        }
        assertTrue("Expected active enemies in arena", activeCount > 0)
        assertTrue("Expected enemy movement animation phase to advance", movedPhasePositive)
    }
}
