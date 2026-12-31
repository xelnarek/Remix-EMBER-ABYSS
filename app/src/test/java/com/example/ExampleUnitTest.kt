package com.example

import com.example.ember.audio.AudioEngine3D
import com.example.ember.game.GameSimulation
import com.example.ember.model.ArenaMutator
import com.example.ember.model.Artifact
import com.example.ember.model.EnemyKind
import com.example.ember.model.GameMode
import com.example.ember.model.GameSettings
import com.example.ember.model.PlayerClass
import com.example.ember.model.WeaponDef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun weaponsAndBestiaryCatalogAreComplete() {
        assertEquals(14, WeaponDef.entries.size)
        assertEquals(7, PlayerClass.entries.size)
        assertTrue(WeaponDef.entries.all { it.altFireName.isNotBlank() && it.altFireCooldown > 1f })

        assertEquals(23, EnemyKind.entries.size)
        assertEquals(4, EnemyKind.entries.count { it.isMiniBoss })
        assertEquals(2, EnemyKind.entries.count { it.isBoss })
        assertEquals(17, EnemyKind.entries.count { !it.isMiniBoss && !it.isBoss })
        assertEquals(18, Artifact.entries.size)
        assertEquals(22, com.example.ember.model.SynergyDef.entries.size)
        assertEquals(13, com.example.ember.model.ForgedRune.entries.size)
        assertTrue(ArenaMutator.entries.size >= 5)

        val defaultSettings = GameSettings(selectedClass = PlayerClass.REAPER, selectedWeaponId = -1)
        assertEquals(WeaponDef.SAWED_REAPER, defaultSettings.effectiveWeapon())
        val overrideSettings = GameSettings(selectedClass = PlayerClass.REAPER, selectedWeaponId = WeaponDef.BLOOD_MORTAR.id)
        assertEquals(WeaponDef.BLOOD_MORTAR, overrideSettings.effectiveWeapon())
    }

    @Test
    fun simulationAltFireAndSnapshotWorkOffline() {
        val narrated = mutableListOf<String>()
        val sim = GameSimulation(
            audio = AudioEngine3D(),
            onRunFinished = {},
            onNarrate = { line, _ -> narrated.add(line) }
        )
        sim.startRun(instant = false)
        assertEquals(GameMode.FLY_IN, sim.mode)
        assertTrue("Expected narrator intro line", narrated.isNotEmpty())

        sim.startRun(instant = true)
        assertEquals(GameMode.PLAYING, sim.mode)

        // Fire alt-fire for each of the 7 weapons and ensure charge consumes cleanly
        WeaponDef.entries.forEach { w ->
            sim.settings = sim.settings.copy(selectedWeaponId = w.id)
            sim.altFireCharge = 1f
            sim.input.altFirePressed = true
            sim.step(1f / 30f)
            assertTrue("Alt-fire should consume charge for ${w.title}", sim.altFireCharge < 0.5f)
            assertFalse(sim.input.altFirePressed)

            val snap = sim.buildSnapshot(60, hdrActive = true)
            assertEquals(w.title, snap.activeWeaponName)
            assertEquals(w.altFireName, snap.altFireName)
            assertTrue(snap.rerollsRemaining >= 2)
        }
    }

    @Test
    fun criticalHealthPostProcessingIntensityRespondsToShield() {
        val sim = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        sim.startRun(instant = true)
        sim.maxShield = 3f
        sim.shield = 3f
        repeat(10) { sim.step(1f / 30f) }
        assertTrue(sim.criticalHealthIntensity < 0.05f)

        sim.shield = 1f
        repeat(20) { sim.step(1f / 30f) }
        assertTrue("Expected critical health intensity to rise at low shield", sim.criticalHealthIntensity > 0.7f)

        sim.shield = 3f
        repeat(40) { sim.step(1f / 30f) }
        assertTrue("Expected critical health intensity to decay after healing", sim.criticalHealthIntensity < 0.25f)
    }

    @Test
    fun difficultySpawnsContractsAndBannerResetWorkCleanly() {
        assertEquals(3, com.example.ember.model.DifficultyTier.entries.size)
        assertEquals(9, com.example.ember.model.MetaUpgrade.entries.size)

        val sim = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        sim.settings = sim.settings.copy(difficulty = com.example.ember.model.DifficultyTier.ACOLYTE)
        sim.startRun(instant = true)

        assertTrue("Expected spawn grace invulnerability", sim.invulnTimer >= 1.5f)
        val snap = sim.buildSnapshot(60, hdrActive = true)
        assertEquals("", snap.narratorLine)
        assertEquals("", snap.subtitleText)
        assertEquals("Łagodny", snap.difficultyLabel)
        assertTrue("Expected active wave contract label", snap.contractText.startsWith("KONTRAKT:"))
        assertEquals(1, snap.runWeaponLevel)

        // All opening enemies must spawn safely far from player
        for (i in 0 until GameSimulation.MAX_ENEMIES) {
            if (!sim.eActive[i]) continue
            val d = kotlin.math.hypot(sim.eX[i] - sim.px, sim.eZ[i] - sim.pz)
            assertTrue("Expected opening enemy distance >= 14f, got $d", d >= 14f)
        }
    }

    @Test
    fun weaponImpactAndChromaticAberrationTriggerAndDecay() {
        val sim = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        sim.settings = sim.settings.copy(autoFire = false)
        sim.startRun(instant = true)
        assertEquals(0f, sim.weaponImpactIntensity, 0.001f)
        assertEquals(0f, sim.weaponFirePulse, 0.001f)

        // Primary weapon fire emits muzzle bloom pulse & chromatic kick scaled by weapon weight
        sim.settings = sim.settings.copy(selectedWeaponId = WeaponDef.RELIC_RIFLE.id)
        sim.fireTimer = 0f
        sim.input.firing = true
        sim.step(1f / 60f)
        sim.input.firing = false
        val riflePulse = sim.weaponFirePulse
        assertTrue("Expected Relic Rifle fire to trigger bloom pulse", riflePulse > 0.25f)
        assertTrue("Expected Relic Rifle fire to trigger chromatic kick", sim.weaponFireAberration > 0.15f)

        sim.weaponFirePulse = 0f
        sim.weaponFireAberration = 0f
        sim.settings = sim.settings.copy(selectedWeaponId = WeaponDef.BLOOD_MORTAR.id)
        sim.fireTimer = 0f
        sim.input.firing = true
        sim.step(1f / 60f)
        sim.input.firing = false
        assertTrue("Expected Blood Mortar fire pulse to exceed Relic Rifle", sim.weaponFirePulse > riflePulse)

        // Every weapon's alt-fire must drive both cosmic fire pulse and impact shockwave
        WeaponDef.entries.forEach { wep ->
            sim.weaponFirePulse = 0f
            sim.weaponFireAberration = 0f
            sim.weaponImpactIntensity = 0f
            sim.settings = sim.settings.copy(selectedWeaponId = wep.id)
            sim.altFireCharge = 1f
            sim.input.altFirePressed = true
            sim.step(1f / 60f)
            assertTrue("Expected alt-fire pulse for ${wep.title}", sim.weaponFirePulse > 0.8f)
            assertTrue("Expected alt-fire impact shock for ${wep.title}", sim.weaponImpactIntensity > 0.5f)
            assertTrue("Expected chromatic aberration for ${wep.title}", sim.chromaticAberration > 0.25f)
            assertTrue("Expected impact age to reset near 0 on fresh blast", sim.weaponImpactAge < 0.05f)
        }

        // Verify smooth decay over time
        repeat(50) { sim.step(1f / 30f) }
        assertTrue("Expected weapon impact intensity to decay back to 0", sim.weaponImpactIntensity < 0.05f)
        assertTrue("Expected weapon fire pulse to decay back to 0", sim.weaponFirePulse < 0.05f)
        assertTrue("Expected fire aberration to decay back to 0", sim.weaponFireAberration < 0.05f)
        assertTrue("Expected chromatic aberration to decay back to 0", sim.chromaticAberration < 0.05f)

        // Ultimate activation also drives cosmic impact + chromatic shockwave
        sim.ultCharge = 1f
        sim.input.ultPressed = true
        sim.step(1f / 60f)
        assertTrue("Expected Ultimate to trigger weapon impact & chromatic shock", sim.weaponImpactIntensity > 0.5f && sim.chromaticAberration > 0.4f)
    }

    @Test
    fun codexEntitiesArtifactsAndLoreAreComplete() {
        assertEquals(23, EnemyKind.entries.size)
        EnemyKind.entries.forEach { entity ->
            assertTrue("Missing loreClassification for ${entity.name}", entity.loreClassification.isNotBlank())
            assertTrue("Missing omenQuote for ${entity.name}", entity.omenQuote.isNotBlank())
            assertTrue("Missing loreText for ${entity.name}", entity.loreText.isNotBlank())
            assertTrue("Missing threatDesc for ${entity.name}", entity.threatDesc.isNotBlank())
            assertTrue("Missing counterDesc for ${entity.name}", entity.counterDesc.isNotBlank())
            assertTrue("Missing sizeClassLabel for ${entity.name}", entity.sizeClassLabel.isNotBlank())
            assertTrue("Missing attackFormLabel for ${entity.name}", entity.attackFormLabel.isNotBlank())
        }

        assertEquals(18, Artifact.entries.size)
        Artifact.entries.forEach { artifact ->
            assertTrue("Missing archiveCode for ${artifact.name}", artifact.archiveCode.isNotBlank())
            assertTrue("Missing originSource for ${artifact.name}", artifact.originSource.isNotBlank())
            assertTrue("Missing omenQuote for ${artifact.name}", artifact.omenQuote.isNotBlank())
            assertTrue("Missing loreText for ${artifact.name}", artifact.loreText.isNotBlank())
            assertTrue("Missing synergyHint for ${artifact.name}", artifact.synergyHint.isNotBlank())
        }

        val chapters = com.example.ember.model.LoreChapter.entries
        assertEquals(12, chapters.size)
        chapters.forEach { ch ->
            assertTrue("Missing romanNumeral for ${ch.name}", ch.romanNumeral.isNotBlank())
            assertTrue("Missing title for ${ch.name}", ch.title.isNotBlank())
            assertTrue("Missing classification for ${ch.name}", ch.classification.isNotBlank())
            assertTrue("Missing epigraph for ${ch.name}", ch.epigraph.isNotBlank())
            assertTrue("Missing chronicle for ${ch.name}", ch.chronicle.isNotBlank())
            assertTrue("Missing fieldNote for ${ch.name}", ch.fieldNote.isNotBlank())
        }
    }

    @Test
    fun evolutionsSynergiesAndBuildSummaryTelemetryWork() {
        val synergies = com.example.ember.model.SynergyDef.entries
        assertEquals(22, synergies.size)
        synergies.forEach { s ->
            assertTrue(s.title.isNotBlank() && s.partA.isNotBlank() && s.partB.isNotBlank() && s.effectSummary.isNotBlank())
        }

        val sim = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        sim.startRun(instant = true)
        val baseSnap = sim.buildSnapshot(60, hdrActive = true)
        assertTrue("Expected positive estimated DPS", baseSnap.estimatedDps > 10f)
        assertEquals(PlayerClass.WANDERER.displayName, baseSnap.className)
        assertTrue("Expected empty synergies on run start", baseSnap.activeSynergies.isEmpty())

        // Pick half of a synergy ("Odbicie Pustki") -> nearSynergyHints should suggest "Grot Zaćmienia"
        val evoRicochet = com.example.ember.model.UpgradeOption(
            id = "evo_ricochet",
            kind = com.example.ember.model.ChoiceKind.EVOLUTION,
            branch = "RYKOSZET",
            title = "Odbicie Pustki",
            description = "+1 przebicie · +12% obrażeń",
            accentHex = 0xFF2DCAD9
        )
        val evoPierceCrit = com.example.ember.model.UpgradeOption(
            id = "evo_pierce_crit",
            kind = com.example.ember.model.ChoiceKind.EVOLUTION,
            branch = "PRECYZJA",
            title = "Grot Zaćmienia",
            description = "+1 przebicie · +25% obrażeń krytycznych",
            accentHex = 0xFF2DCAD9
        )
        sim.selectChoice(evoRicochet)
        val midSnap = sim.buildSnapshot(60, hdrActive = true)
        assertTrue(midSnap.dmgMultEffective > baseSnap.dmgMultEffective)
        assertTrue(midSnap.pierceTotal >= 1)
        assertTrue(
            "Expected near-synergy hint for Pryzmat Odbicia",
            midSnap.nearSynergyHints.any { it.contains("Pryzmat Odbicia") && it.contains("Grot Zaćmienia") }
        )

        // Complete the pair -> Pryzmat Odbicia awakens and weapon overdrive advances to level 2
        sim.selectChoice(evoPierceCrit)
        val synSnap = sim.buildSnapshot(60, hdrActive = true)
        assertTrue("Expected Pryzmat Odbicia synergy to unlock", synSnap.activeSynergies.contains("Pryzmat Odbicia"))
        assertEquals(2, synSnap.runWeaponLevel)
        assertTrue("Expected higher DPS after synergy + overdrive", synSnap.estimatedDps > baseSnap.estimatedDps)

        // Verify new evolution "Pogłos Relikwii" refunds >=18% alt-fire charge immediately after firing Alt
        val evoAltEcho = com.example.ember.model.UpgradeOption(
            id = "evo_alt_echo",
            kind = com.example.ember.model.ChoiceKind.EVOLUTION,
            branch = "ALT-OGIEŃ",
            title = "Pogłos Relikwii",
            description = "+28% obr. Alt-Ognia · zwraca +18% ładunku",
            accentHex = 0xFFFFB703
        )
        sim.selectChoice(evoAltEcho)
        sim.altFireCharge = 1f
        sim.input.altFirePressed = true
        sim.step(1f / 60f)
        assertTrue("Expected Pogłos Relikwii to refund at least 18% Alt-Fire charge", sim.altFireCharge >= 0.17f)
    }

    @Test
    fun postProcessingSettingsHaveValidDefaultsAndConfigurability() {
        val settings = GameSettings()
        assertTrue(settings.filmGrainEnabled)
        assertEquals(0.50f, settings.filmGrainIntensity, 0.001f)
        assertTrue(settings.chromaticAberrationEnabled)
        assertEquals(1.0f, settings.chromaticIntensity, 0.001f)
        assertFalse(settings.motionBlurEnabled)
        assertEquals(0.50f, settings.motionBlurIntensity, 0.001f)
        assertEquals(1.0f, settings.acesExposure, 0.001f)
        assertEquals(1.0f, settings.acesContrast, 0.001f)

        val customized = settings.copy(
            filmGrainEnabled = false,
            filmGrainIntensity = 0.85f,
            chromaticAberrationEnabled = false,
            chromaticIntensity = 1.45f,
            motionBlurEnabled = true,
            motionBlurIntensity = 0.75f,
            acesExposure = 1.25f,
            acesContrast = 1.15f
        )
        assertFalse(customized.filmGrainEnabled)
        assertEquals(0.85f, customized.filmGrainIntensity, 0.001f)
        assertTrue(customized.motionBlurEnabled)
        assertEquals(1.25f, customized.acesExposure, 0.001f)
    }
}
