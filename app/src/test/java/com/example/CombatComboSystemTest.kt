package com.example

import com.example.ember.audio.AudioEngine3D
import com.example.ember.game.GameSimulation
import com.example.ember.model.EnemyKind
import com.example.ember.model.GameSettings
import com.example.ember.model.WeaponDef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CombatComboSystemTest {

    private fun newSim(weapon: WeaponDef = WeaponDef.RELIC_RIFLE): GameSimulation {
        val sim = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        sim.settings = GameSettings(
            selectedWeaponId = weapon.id,
            autoFire = false,
            simpleMobileControls = false
        )
        sim.startRun(instant = true)
        return sim
    }

    @Test
    fun comboIncrementsAndRefreshesTimerOnHits() {
        val sim = newSim()
        assertEquals(0, sim.comboHits)
        assertEquals(0f, sim.comboTimer, 0.001f)
        assertEquals(1.0f, sim.comboDamageMultiplier(), 0.001f)

        // First hit
        sim.registerComboHit(0f, 1f, 0f, isCrit = false)
        assertEquals(1, sim.comboHits)
        assertEquals(GameSimulation.COMBO_WINDOW_BASE, sim.comboTimer, 0.01f)
        assertEquals(1, sim.maxCombo)

        // 4 more hits to reach 5
        repeat(4) {
            sim.registerComboHit(0f, 1f, 0f, isCrit = false)
        }
        assertEquals(5, sim.comboHits)
        assertEquals(1.10f, sim.comboDamageMultiplier(), 0.001f)
        assertEquals(5, sim.maxCombo)
    }

    @Test
    fun comboDamageMultiplierTiersScaleCorrectly() {
        val sim = newSim()

        sim.comboHits = 0
        assertEquals(1.00f, sim.comboDamageMultiplier(), 0.001f)

        sim.comboHits = 4
        assertEquals(1.00f, sim.comboDamageMultiplier(), 0.001f)

        sim.comboHits = 5
        assertEquals(1.10f, sim.comboDamageMultiplier(), 0.001f)

        sim.comboHits = 9
        assertEquals(1.10f, sim.comboDamageMultiplier(), 0.001f)

        sim.comboHits = 10
        assertEquals(1.22f, sim.comboDamageMultiplier(), 0.001f)

        sim.comboHits = 19
        assertEquals(1.22f, sim.comboDamageMultiplier(), 0.001f)

        sim.comboHits = 20
        assertEquals(1.38f, sim.comboDamageMultiplier(), 0.001f)

        sim.comboHits = 34
        assertEquals(1.38f, sim.comboDamageMultiplier(), 0.001f)

        sim.comboHits = 35
        assertEquals(1.60f, sim.comboDamageMultiplier(), 0.001f)

        sim.comboHits = 49
        assertEquals(1.60f, sim.comboDamageMultiplier(), 0.001f)

        sim.comboHits = 50
        assertEquals(2.00f, sim.comboDamageMultiplier(), 0.001f)

        sim.comboHits = 120
        assertEquals(2.00f, sim.comboDamageMultiplier(), 0.001f)
    }

    @Test
    fun damageEnemyScalesBonusDamageWithComboMultiplier() {
        val sim = newSim()

        // Setup enemy 0
        sim.eActive[0] = true
        sim.eKind[0] = EnemyKind.CULTIST.id
        sim.eX[0] = 0f
        sim.eY[0] = 1f
        sim.eZ[0] = 5f
        sim.eHp[0] = 1000f
        sim.eMaxHp[0] = 1000f
        sim.eDissolve[0] = 0f

        // Initial hit at 0 combo
        sim.comboHits = 0
        sim.comboTimer = 0f
        val hpBefore1 = sim.eHp[0]
        sim.damageEnemy(0, 40f, isCrit = false)
        val dealtBase = hpBefore1 - sim.eHp[0]
        assertTrue("Base damage dealt must be positive", dealtBase > 0f)

        // Reset enemy HP and set high combo
        sim.eHp[0] = 1000f
        sim.comboHits = 50
        sim.comboTimer = 2.0f
        val hpBefore2 = sim.eHp[0]
        sim.damageEnemy(0, 40f, isCrit = false)
        val dealtCombo = hpBefore2 - sim.eHp[0]

        // At 50+ combo, multiplier is 2.0x, so dealtCombo should be approximately 2.0x dealtBase
        val ratio = dealtCombo / dealtBase
        assertEquals("Damage with 50+ combo should scale by 2.0x", 2.0f, ratio, 0.05f)
    }

    @Test
    fun thermalEmberParticlesSpawnedOnComboHits() {
        val sim = newSim()

        // Clear existing particles
        for (i in 0 until GameSimulation.MAX_PARTICLES) {
            sim.ptActive[i] = false
        }

        // Trigger combo hit at high tier
        sim.comboHits = 15
        sim.registerComboHit(2f, 1f, 3f, isCrit = true)

        var foundKind8 = false
        var countKind8 = 0
        for (i in 0 until GameSimulation.MAX_PARTICLES) {
            if (sim.ptActive[i] && sim.ptKind[i] == 8.toByte()) {
                foundKind8 = true
                countKind8++
                assertTrue("Thermal ember cinder should rise upward (ptVy > 0)", sim.ptVy[i] > 0f)
                assertTrue("Thermal cinder size should be positive", sim.ptSize[i] > 0f)
                assertTrue("Thermal cinder life should be positive", sim.ptLife[i] > 0f)
            }
        }
        assertTrue("registerComboHit must spawn thermal ember particles (ptKind == 8)", foundKind8)
        assertTrue("Crit combo hit should spawn multiple ember particles", countKind8 >= 4)

        // Step simulation and verify particle physics step runs without error
        sim.step(1f / 60f)
        assertTrue("Particles should remain active after a frame", sim.ptActive.any { it })
    }

    @Test
    fun comboDecaysWhenWindowExpires() {
        val sim = newSim()
        sim.comboHits = 12
        sim.comboTimer = 0.05f
        sim.maxCombo = 12

        // Advance beyond remaining window (step 10 fixed frames = ~0.16s > 0.05s)
        repeat(10) {
            sim.step(1f / 60f)
        }

        assertEquals("Combo hits should reset to 0 when window expires", 0, sim.comboHits)
        assertEquals("Combo timer should decay to 0", 0f, sim.comboTimer, 0.001f)
        assertEquals("Max combo must be preserved after decay", 12, sim.maxCombo)
    }

    @Test
    fun comboHalvedWhenPlayerTakesDamage() {
        val sim = newSim()
        sim.invulnTimer = 0f
        sim.comboHits = 24
        sim.comboTimer = 2.0f
        sim.maxCombo = 24

        // Hurt player
        sim.hurtPlayer(0f, 0f, heavy = false)

        assertEquals("Combo hits should be halved on taking damage", 12, sim.comboHits)
        assertTrue("Combo timer should still have time remaining", sim.comboTimer > 0f)
        assertEquals("Max combo must stay at peak", 24, sim.maxCombo)
    }

    @Test
    fun hudSnapshotReflectsComboState() {
        val sim = newSim()
        sim.comboHits = 20
        sim.comboTimer = 1.2f
        sim.maxCombo = 30

        val snap = sim.buildSnapshot(fpsEstimate = 60, hdrActive = false)

        assertEquals(20, snap.comboHits)
        assertEquals(1.38f, snap.comboMultiplier, 0.001f)
        assertEquals(1.2f / GameSimulation.COMBO_WINDOW_BASE, snap.comboTimerNorm, 0.02f)
        assertEquals(30, snap.maxCombo)
    }
}
