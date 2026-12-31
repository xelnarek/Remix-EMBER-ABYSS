package com.example.ember.desktop

import com.example.ember.audio.AudioEngine3D
import com.example.ember.game.GameSimulation
import com.example.ember.model.*

object DesktopArsenalTest {
    private fun assertTrue(value: Boolean) = check(value)
    private fun assertTrue(message: String,value: Boolean) = check(value){message}
    private fun assertEquals(message: String,expected: Float,actual: Float,epsilon: Float) = check(kotlin.math.abs(expected-actual)<=epsilon){message}
    private fun assertFalse(value: Boolean) = check(!value)
    private fun assertEquals(expected: Any, actual: Any) = check(expected == actual) { "Expected $expected, actual $actual" }
    private fun assertEquals(expected: Float, actual: Float, epsilon: Float) = check(kotlin.math.abs(expected-actual) <= epsilon) { "Expected $expected, actual $actual" }
    @JvmStatic fun main(args: Array<String>) {
        oldIdsRemainAndBothRelicsAreSelectable()
        compassRewardsAirborneButNotGroundedShots()
        hourglassProjectileAppliesTimedSlowOnActualImpact()
        frostZoneIsRemoteAndLimitedInRadius()
        newSynergiesRequireBothPiecesAndAffectGameplay()
        println("5 desktop arsenal gameplay tests PASS")
    }
    private fun sim(weapon: WeaponDef): GameSimulation =
        GameSimulation(audio = AudioEngine3D(), onRunFinished = {}).apply {
            settings = GameSettings(selectedWeaponId = weapon.id, autoFire = false, simpleMobileControls = false)
            startRun(instant = true)
        }

    private fun fireDirect(sim: GameSimulation) {
        GameSimulation::class.java.getDeclaredMethod("fireWeapon").apply { isAccessible = true }.invoke(sim)
    }

    private fun alternateDirect(sim: GameSimulation) {
        sim.altFireCharge = 1f
        GameSimulation::class.java.getDeclaredMethod("tryAltFire").apply { isAccessible = true }.invoke(sim)
    }

    private fun pellet(sim: GameSimulation): Int = sim.pActive.indices.first { sim.pActive[it] && sim.pFriendly[it] }

    fun oldIdsRemainAndBothRelicsAreSelectable() {
        assertEquals((0..11).toList(), WeaponDef.entries.map { it.id })
        assertEquals(WeaponDef.ECLIPSE_SCYTHE, WeaponDef.byId(9))
        assertEquals(WeaponDef.AETHER_COMPASS, GameSettings(selectedWeaponId = 10).effectiveWeapon())
        assertEquals(WeaponDef.FROST_HOURGLASS, GameSettings(selectedWeaponId = 11).effectiveWeapon())
        assertEquals(WeaponDef.RELIC_RIFLE, WeaponDef.byId(99))
    }

    fun compassRewardsAirborneButNotGroundedShots() {
        val ground = sim(WeaponDef.AETHER_COMPASS)
        ground.grounded = true
        fireDirect(ground)
        val air = sim(WeaponDef.AETHER_COMPASS)
        air.grounded = false
        fireDirect(air)
        assertEquals(ground.pDmg[pellet(ground)] * 1.30f, air.pDmg[pellet(air)], 0.001f)
        val altar = sim(WeaponDef.AETHER_COMPASS)
        alternateDirect(altar)
        assertEquals(3, altar.pActive.indices.count { altar.pActive[it] && altar.pFriendly[it] })
        assertTrue(altar.altFireCharge < 0.1f)
        assertTrue("Aether ALT has a visible pulse",altar.weaponImpactIntensity>0f)
    }

    fun hourglassProjectileAppliesTimedSlowOnActualImpact() {
        val s = sim(WeaponDef.FROST_HOURGLASS)
        fireDirect(s)
        val p = pellet(s)
        // Route the actual spawned projectile across a stationary target on clear ground.
        s.px = 0f; s.pz = 28f; s.py = ArenaLayout.groundHeightAt(0f, 28f)
        s.pX[p] = 0f; s.pY[p] = 1.25f; s.pZ[p] = 21f
        s.pVx[p] = 0f; s.pVy[p] = 0f; s.pVz[p] = -195f
        s.eActive[0] = true; s.eKind[0] = EnemyKind.CULTIST.id
        s.eX[0] = 0f; s.eY[0] = 1.2f; s.eZ[0] = 18f
        s.eHp[0] = 300f; s.eMaxHp[0] = 300f
        s.step(1f / 30f)
        assertTrue(s.eHp[0] < 300f)
        assertTrue(s.eSlowTimer[0] > 1.6f)
        assertTrue((s.eStatus[0] and StatusFlags.SLOWED.bit) != 0)
    }

    fun frostZoneIsRemoteAndLimitedInRadius() {
        val s = sim(WeaponDef.FROST_HOURGLASS)
        s.px = 0f; s.pz = 28f; s.py = ArenaLayout.groundHeightAt(0f, 28f)
        s.yaw = 0f; s.pitch = 0f
        GameSimulation::class.java.getDeclaredMethod("syncPlayerCamera").apply { isAccessible = true }.invoke(s)
        s.eActive.fill(false)
        for (i in 0..1) {
            s.eActive[i] = true; s.eKind[i] = EnemyKind.CULTIST.id
            s.eHp[i] = 1000f; s.eMaxHp[i] = 1000f
            s.eX[i] = if (i == 0) 0f else 10f; s.eY[i] = s.camY; s.eZ[i] = 18f
        }
        alternateDirect(s)
        assertTrue("Aim-point target affected", s.eHp[0] < 1000f && s.eSlowTimer[0] >= 3.2f)
        assertEquals("Outside radius unharmed", 1000f, s.eHp[1], 0f)
        assertEquals(0f, s.eSlowTimer[1], 0f)
    }

    fun newSynergiesRequireBothPiecesAndAffectGameplay() {
        val s = sim(WeaponDef.AETHER_COMPASS)
        val perk = UpgradeOption("evo_aether_vector", ChoiceKind.EVOLUTION, "MOBILITY", "Wektor Eteru", "", 0L)
        val acrobat = UpgradeOption("evo_acrobat", ChoiceKind.EVOLUTION, "MOBILITY", "Taniec Pustki", "", 0L)
        s.selectChoice(perk)
        assertFalse(SynergyDef.AETHER_ASCENSION.matches(listOf("Wektor Eteru"), emptyList()))
        s.selectChoice(acrobat)
        assertTrue(s.activeSynergies.contains(SynergyDef.AETHER_ASCENSION.title))
        assertTrue(SynergyDef.AETHER_ASCENSION.matches(listOf("Wektor Eteru", "Taniec Pustki"), emptyList()))
        s.grounded = false
        fireDirect(s)
        val regular = sim(WeaponDef.AETHER_COMPASS)
        regular.grounded = false
        fireDirect(regular)
        assertEquals(regular.pDmg[pellet(regular)] * 1.15f * 1.20f * 1.08f, s.pDmg[pellet(s)], 0.001f)
        assertTrue(SynergyDef.WINTER_JUDGMENT.matches(listOf("Echo Klepsydry", "Pieczęć Mrozu"), emptyList()))
    }
}
