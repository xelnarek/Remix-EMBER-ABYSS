package com.example

import com.example.ember.audio.AudioEngine3D
import com.example.ember.game.GameSimulation
import com.example.ember.model.Artifact
import com.example.ember.model.ChoiceKind
import com.example.ember.model.EnemyKind
import com.example.ember.model.ForgedRune
import com.example.ember.model.GameSettings
import com.example.ember.model.StatusFlags
import com.example.ember.model.UpgradeOption
import com.example.ember.model.WeaponDef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentExpansionTest {

    private fun startSim(
        weapon: WeaponDef = WeaponDef.RELIC_RIFLE,
        runes: Set<String> = emptySet()
    ): GameSimulation {
        val sim = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        sim.settings = GameSettings(selectedWeaponId = weapon.id, autoFire = false)
        sim.forgedRunes = runes
        sim.startRun(instant = true)
        return sim
    }

    @Test
    fun allFourteenWeaponsEmitConfiguredProjectileVisualsAndHitStyles() {
        WeaponDef.entries.forEach { wep ->
            val sim = startSim(weapon = wep)
            for (i in 0 until GameSimulation.MAX_PROJ) sim.pActive[i] = false
            sim.fireTimer = 0f
            sim.input.firing = true
            sim.step(1f / 60f)
            sim.input.firing = false

            var foundIdx = -1
            for (i in 0 until GameSimulation.MAX_PROJ) {
                if (sim.pActive[i] && sim.pFriendly[i]) {
                    foundIdx = i
                    break
                }
            }
            assertTrue("Expected active projectile after firing ${wep.name}", foundIdx >= 0)
            assertEquals("Visual kind mismatch for ${wep.name}", wep.visualKind, sim.pVisualKind[foundIdx])
            assertEquals("Hit style mismatch for ${wep.name}", wep.hitStyle, sim.pHitStyle[foundIdx])

            if (wep == WeaponDef.PRISM_SPLITTER) {
                assertTrue("PRISM_SPLITTER should bounce", sim.pBounce[foundIdx] >= 2)
            }
            if (wep == WeaponDef.PENANCE_RIPPER) {
                assertTrue("PENANCE_RIPPER should bounce", sim.pBounce[foundIdx] >= 1)
                assertEquals(3, sim.pVisualKind[foundIdx])
            }
        }
    }

    @Test
    fun newWeaponsAltFiresAndForgedRunesOperateCleanly() {
        val newWeapons = listOf(
            WeaponDef.IMPALE_REPEATER,
            WeaponDef.RIME_CONDUIT,
            WeaponDef.PRISM_SPLITTER,
            WeaponDef.PENANCE_RIPPER
        )
        newWeapons.forEach { wep ->
            val sim = startSim(
                weapon = wep,
                runes = setOf(
                    ForgedRune.IMPALE_ANCHOR.name,
                    ForgedRune.RIME_CRYSTAL.name,
                    ForgedRune.PRISM_REFLECTION.name,
                    ForgedRune.RIPPER_BLEED.name
                )
            )
            sim.eActive[0] = true
            sim.eKind[0] = EnemyKind.SQUID.id
            sim.eX[0] = sim.px; sim.eY[0] = 1.6f; sim.eZ[0] = sim.pz - 6f
            sim.eHp[0] = 600f; sim.eMaxHp[0] = 600f; sim.eDissolve[0] = 0f

            for (i in 0 until GameSimulation.MAX_PROJ) sim.pActive[i] = false
            sim.altFireCharge = 1f
            sim.input.altFirePressed = true
            sim.step(1f / 60f)
            assertTrue("Alt-fire should spend charge for ${wep.name}", sim.altFireCharge < 0.5f)
            var activeCount = 0
            for (i in 0 until GameSimulation.MAX_PROJ) if (sim.pActive[i] && sim.pFriendly[i]) activeCount++
            assertTrue("Expected alt-fire projectiles for ${wep.name}", activeCount > 0)
        }
    }

    @Test
    fun spawnHitEffectsEmitsDistinctParticleKindsPerWeaponStyle() {
        val sim = startSim()
        for (i in 0 until sim.ptActive.size) sim.ptActive[i] = false

        sim.spawnHitEffects(0f, 1.5f, 0f, hitStyle = 2, isCrit = true) // Frost splinters + ring
        sim.spawnHitEffects(2f, 1.5f, 0f, hitStyle = 3, isCrit = false) // Lightning arcs
        sim.spawnHitEffects(4f, 1.5f, 0f, hitStyle = 5, isCrit = true) // Iron shatter flakes

        val activeKinds = (96 until sim.ptActive.size)
            .filter { sim.ptActive[it] }
            .map { sim.ptKind[it].toInt() }
            .toSet()

        assertTrue("Expected frost crystal particles (kind 5)", activeKinds.contains(5))
        assertTrue("Expected lightning arc particles (kind 6)", activeKinds.contains(6))
        assertTrue("Expected expanding shockwave ring (kind 7)", activeKinds.contains(7))
        assertTrue("Expected metal/armor flakes (kind 3)", activeKinds.contains(3))
    }

    private fun grantArt(sim: GameSimulation, art: Artifact) {
        sim.selectChoice(
            UpgradeOption("art_${art.name}", ChoiceKind.ARTIFACT, "ARTEFAKT", art.title, art.desc, art.accentHex)
        )
    }

    @Test
    fun volatileBloodUrnsDetonateDamagingEnemiesRestoringSanityAndDroppingVitalityOrb() {
        val sim = startSim()
        assertTrue("Expected arena Blood Urns to spawn at run start", sim.urnActive.any { it })

        val urnIdx = sim.urnActive.indexOfFirst { it }
        grantArt(sim, Artifact.BLOOD_URN_SEAL)
        sim.sanity = 60f

        // Place an enemy right beside the urn and clear all gems first
        for (g in 0 until GameSimulation.MAX_GEMS) sim.gActive[g] = false
        sim.eActive[0] = true
        sim.eKind[0] = EnemyKind.CULTIST.id
        sim.eX[0] = sim.urnX[urnIdx] + 1.5f
        sim.eY[0] = 1.6f
        sim.eZ[0] = sim.urnZ[urnIdx]
        sim.eHp[0] = 500f
        sim.eMaxHp[0] = 500f
        sim.eDissolve[0] = 0f

        sim.damageUrn(urnIdx, 100f)

        assertFalse("Destroyed urn should deactivate", sim.urnActive[urnIdx])
        assertTrue("Urn explosion should damage nearby enemy", sim.eHp[0] < 500f)
        assertTrue("Urn explosion should restore player sanity", sim.sanity > 60f)
        assertEquals("URNA KRWI ROZBITA!", sim.buildSnapshot(60, true).subtitleText)
        assertTrue(
            "Expected Crimson Blood Vitality orb (gValue == 99) from destroyed urn",
            (0 until GameSimulation.MAX_GEMS).any { sim.gActive[it] && sim.gValue[it] == 99 }
        )
    }

    @Test
    fun ironPhalanxGuardBreakStunsClearsTelegraphAndTriggersSubtitle() {
        val sim = startSim()
        grantArt(sim, Artifact.CRYO_RELIQUARY)
        sim.selectChoice(
            UpgradeOption("evo_shield_breaker", ChoiceKind.EVOLUTION, "PRZEŁAMANIE", "Przełamanie", "Test", 0xFFFFB703)
        )
        sim.selectChoice(
            UpgradeOption("evo_heavy_impact", ChoiceKind.EVOLUTION, "SIŁA", "Ciężki Uderz", "Test", 0xFFFFB703)
        )

        sim.eActive[0] = true
        sim.eKind[0] = EnemyKind.IRON_PHALANX.id
        sim.eX[0] = sim.px
        sim.eY[0] = 1.6f
        sim.eZ[0] = sim.pz - 5f
        sim.eHp[0] = 800f
        sim.eMaxHp[0] = 800f
        sim.eTelegraph[0] = 0.8f
        sim.eStunTimer[0] = 0f
        sim.eDissolve[0] = 0f
        sim.altFireCharge = 0.2f

        sim.triggerGuardBreak(0, 60f)

        assertTrue("Guard break must stun Iron Phalanx", sim.eStunTimer[0] >= 2f)
        assertEquals(0f, sim.eTelegraph[0], 0.001f)
        assertTrue((sim.eStatus[0] and StatusFlags.STUNNED.bit) != 0)
        assertTrue("Cryo Reliquary should slow targets on Guard Break", (sim.eStatus[0] and StatusFlags.SLOWED.bit) != 0)
        assertTrue("Guard break should deal heavy damage", sim.eHp[0] < 700f)
        assertTrue("Guard break should refund Alt-Fire charge", sim.altFireCharge > 0.25f)
        assertEquals("PRZEŁAMANIE!", sim.buildSnapshot(60, true).subtitleText)
    }

    @Test
    fun plagueCenserHazardPoolsAndRimeShatterSynergyWork() {
        val sim = startSim()
        for (i in 0 until GameSimulation.MAX_HAZARDS) sim.hActive[i] = false
        sim.spawnHazard(5f, 5f, radius = 3.2f, duration = 4f, type = 2)
        assertTrue("Expected toxic hazard pool to be active", sim.hActive[0])
        assertEquals(2, sim.hType[0])

        grantArt(sim, Artifact.CRYO_RELIQUARY)
        sim.selectChoice(
            UpgradeOption("evo_frost_breath", ChoiceKind.EVOLUTION, "MRÓZ", "Lodowy Oddech", "Test", 0xFF72EFDD)
        )
        sim.selectChoice(
            UpgradeOption("evo_frost_seal", ChoiceKind.EVOLUTION, "MRÓZ", "Pieczęć Mrozu", "Test", 0xFF39D2C0)
        )
        val snap = sim.buildSnapshot(60, hdrActive = true)
        assertTrue(
            "Expected Wieczna Zima synergy to activate",
            snap.activeSynergies.contains("Wieczna Zima")
        )
    }
}
