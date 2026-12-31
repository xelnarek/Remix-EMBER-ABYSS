package com.example

import com.example.ember.audio.AudioEngine3D
import com.example.ember.game.GameSimulation
import com.example.ember.model.Artifact
import com.example.ember.model.ChoiceKind
import com.example.ember.model.EnemyKind
import com.example.ember.model.ForgedRune
import com.example.ember.model.GameSettings
import com.example.ember.model.LoreChapter
import com.example.ember.model.StatusFlags
import com.example.ember.model.SynergyDef
import com.example.ember.model.UpgradeOption
import com.example.ember.model.WeaponDef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OverhaulMechanicsTest {

    private fun newSim(weapon: WeaponDef = WeaponDef.STORM_GLAIVE, runes: Set<String> = emptySet()): GameSimulation {
        val sim = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        sim.settings = GameSettings(selectedWeaponId = weapon.id)
        sim.forgedRunes = runes
        sim.startRun(instant = true)
        return sim
    }

    @Test
    fun expandedContentCatalogCountsMatch() {
        assertEquals(16, WeaponDef.entries.size)
        assertEquals(16, WeaponDef.entries.map { it.id }.toSet().size)
        assertEquals(12, LoreChapter.entries.size)
        assertEquals(18, Artifact.entries.size)
        assertEquals(13, ForgedRune.entries.size)
        assertEquals(24, SynergyDef.entries.size)
    }

    @Test
    fun newWeaponsAltFireAndShatterComboWork() {
        for (wep in listOf(WeaponDef.STORM_GLAIVE, WeaponDef.ASH_CENSER, WeaponDef.ECLIPSE_SCYTHE)) {
            val sim = newSim(weapon = wep)
            // Position two enemies near player for combo/alt-fire checks
            sim.eActive[0] = true
            sim.eKind[0] = EnemyKind.SQUID.id
            sim.eX[0] = sim.px; sim.eY[0] = 1.6f; sim.eZ[0] = sim.pz - 4f
            sim.eHp[0] = 500f; sim.eMaxHp[0] = 500f; sim.eDissolve[0] = 0f

            sim.eActive[1] = true
            sim.eKind[1] = EnemyKind.SQUID.id
            sim.eX[1] = sim.px + 2.5f; sim.eY[1] = 1.6f; sim.eZ[1] = sim.pz - 4f
            sim.eHp[1] = 500f; sim.eMaxHp[1] = 500f; sim.eDissolve[1] = 0f

            sim.altFireCharge = 1f
            sim.input.altFirePressed = true
            sim.step(1f / 60f)

            assertTrue("Alt-fire should spend charge for ${wep.name}", sim.altFireCharge < 0.5f)
            if (wep == WeaponDef.STORM_GLAIVE) {
                assertTrue("STORM_GLAIVE alt-fire should damage enemy", sim.eHp[0] < 500f)
                assertTrue("STORM_GLAIVE alt-fire should stun enemy", sim.eStunTimer[0] > 0f)
            } else if (wep == WeaponDef.ASH_CENSER) {
                assertTrue("ASH_CENSER alt-fire should slow enemy", sim.eSlowTimer[0] > 0f)
            } else {
                assertTrue("ECLIPSE_SCYTHE alt-fire should mark enemy", sim.eMarkTimer[0] > 0f)
            }
        }
    }

    @Test
    fun shatterComboAndSynergyActivateCorrectly() {
        val sim = newSim(
            weapon = WeaponDef.ECLIPSE_SCYTHE,
            runes = setOf(ForgedRune.ECLIPSE_HARVEST.name)
        )
        // Select both evolutions required for SHATTER_STORM synergy
        sim.selectChoice(UpgradeOption("evo_shatter_core", ChoiceKind.EVOLUTION, "KOMBO", "Rdzeń Rozłamu", "", 0xFF56CFE1))
        sim.selectChoice(UpgradeOption("evo_frost_seal", ChoiceKind.EVOLUTION, "MRÓZ", "Pieczęć Mrozu", "", 0xFF39D2C0))
        assertTrue(sim.activeSynergies.contains(SynergyDef.SHATTER_STORM.title))

        // Set up slowed + marked enemy next to a neighbor and trigger ROZŁAM via Bell strike
        sim.eActive[0] = true; sim.eKind[0] = EnemyKind.SQUID.id
        sim.eX[0] = sim.px; sim.eY[0] = 1.6f; sim.eZ[0] = sim.pz - 3f
        sim.eHp[0] = 600f; sim.eMaxHp[0] = 600f; sim.eDissolve[0] = 0f
        sim.eSlowTimer[0] = 3f; sim.eMarkTimer[0] = 3f; sim.eShatterCd[0] = 0f
        sim.eStatus[0] = StatusFlags.SLOWED.bit or StatusFlags.MARKED.bit

        sim.eActive[1] = true; sim.eKind[1] = EnemyKind.SQUID.id
        sim.eX[1] = sim.px + 4.5f; sim.eY[1] = 1.6f; sim.eZ[1] = sim.pz - 3f
        sim.eHp[1] = 600f; sim.eMaxHp[1] = 600f; sim.eDissolve[1] = 0f

        sim.bellCharge = 1f
        sim.input.bellPressed = true
        sim.step(1f / 60f)

        assertTrue("Shatter combo should set cooldown", sim.eShatterCd[0] > 0f)
        assertTrue("Shatter AoE should slow neighboring enemy with SHATTER_STORM", sim.eSlowTimer[1] > 0f)
        assertTrue("Neighbor should take shatter + bell damage", sim.eHp[1] < 520f)
    }
}
