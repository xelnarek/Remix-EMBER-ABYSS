package com.example

import com.example.ember.audio.AudioEngine3D
import com.example.ember.game.GameSimulation
import com.example.ember.model.ArenaLayout
import com.example.ember.model.EnemyKind
import com.example.ember.model.GameSettings
import com.example.ember.model.ObstacleKind
import com.example.ember.model.WeaponDef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CollisionAndWeaponPhysicsTest {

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
    fun ambientParticlesHaveNoBrazierFlameColumns() {
        val sim = newSim()
        for (i in 0 until 96) {
            if (sim.ptActive[i]) {
                assertTrue(
                    "Ambient dust particle $i must stay low-altitude without torch flame columns",
                    sim.ptY[i] <= 5.0f
                )
                assertTrue(
                    "Ambient dust particle $i must stay subtle instead of bright torch orange",
                    sim.ptR[i] <= 0.75f && sim.ptG[i] <= 0.75f
                )
            }
        }
    }

    @Test
    fun softCrowdSeparationAndContactKnockbackWorkAndRespectDash() {
        val sim = newSim()
        sim.px = 0f
        sim.pz = 18.5f
        sim.py = ArenaLayout.groundHeightAt(sim.px, sim.pz)

        // Place enemy overlapping slightly forward of hero (-Z)
        sim.eActive[0] = true
        sim.eKind[0] = EnemyKind.CULTIST.id
        sim.eX[0] = sim.px
        sim.eZ[0] = sim.pz - 0.55f
        sim.eY[0] = ArenaLayout.groundHeightAt(sim.eX[0], sim.eZ[0]) + 1.2f
        sim.eHp[0] = 200f
        sim.eMaxHp[0] = 200f
        sim.eDissolve[0] = 0f

        sim.step(1f / 60f)

        val distAfter = hypot(sim.px - sim.eX[0], sim.pz - sim.eZ[0])
        assertTrue(
            "Hero and overlapping enemy should separate softly on contact (dist=$distAfter)",
            distAfter > 0.7f
        )
        assertTrue(
            "Hero should receive directional pushback away from enemy (+Z direction)",
            sim.vz > 1.0f
        )

        // Dash triggered via GameInput should prevent enemy contact knockback from stalling forward momentum
        val dashSim = newSim()
        dashSim.px = 0f
        dashSim.pz = 18.5f
        dashSim.py = ArenaLayout.groundHeightAt(dashSim.px, dashSim.pz)
        dashSim.yaw = 0f
        dashSim.input.moveY = 1f
        dashSim.input.dashPressed = true

        dashSim.eActive[0] = true
        dashSim.eKind[0] = EnemyKind.CULTIST.id
        dashSim.eX[0] = dashSim.px
        dashSim.eZ[0] = dashSim.pz - 0.45f
        dashSim.eY[0] = ArenaLayout.groundHeightAt(dashSim.eX[0], dashSim.eZ[0]) + 1.2f
        dashSim.eHp[0] = 200f
        dashSim.eMaxHp[0] = 200f
        dashSim.eDissolve[0] = 0f

        dashSim.step(1f / 60f)
        assertTrue(
            "Active dash should keep forward velocity instead of reversing from enemy contact (vz=${dashSim.vz})",
            dashSim.vz < -10f
        )
    }

    @Test
    fun coverCollisionSupportsHeightClearanceOverLowSarcophagus() {
        val sarc = ArenaLayout.obstacles.first { it.kind == ObstacleKind.SARCOPHAGUS }
        val baseH = ArenaLayout.groundHeightAt(sarc.x, sarc.z)
        val topH = baseH + sarc.height

        val sim = newSim()
        // Grounded hero placed inside sarcophagus footprint should be pushed out
        sim.px = sarc.x
        sim.pz = sarc.z
        sim.py = baseH
        sim.step(1f / 60f)
        val pushedOutside = abs(sim.px - sarc.x) >= sarc.halfW + 0.5f || abs(sim.pz - sarc.z) >= sarc.halfD + 0.5f
        assertTrue("Grounded hero inside sarcophagus must be pushed outside cover", pushedOutside)

        // Elevated hero above sarcophagus lid should land/stand cleanly on coverTopAt without sideways ejection
        val highSim = newSim()
        highSim.px = sarc.x
        highSim.pz = sarc.z
        highSim.py = topH + 0.08f
        highSim.vy = -1.5f
        highSim.step(1f / 60f)
        assertTrue("Elevated hero should stay centered over sarcophagus", abs(highSim.px - sarc.x) < 0.25f)
        assertTrue("Elevated hero should stand on sarcophagus lid height", highSim.py >= topH - 0.02f)
    }

    @Test
    fun sweptProjectileHitsEnemyWithoutTunneling() {
        val sim = newSim()
        sim.px = 0f
        sim.pz = 28f
        sim.py = ArenaLayout.groundHeightAt(sim.px, sim.pz)

        // Place grounded Cultist on flat arena ground at z=18f (hover offset ~1.2m)
        sim.eActive[0] = true
        sim.eKind[0] = EnemyKind.CULTIST.id
        sim.eX[0] = 0f
        sim.eZ[0] = 18f
        sim.eY[0] = 1.2f
        sim.eHp[0] = 300f
        sim.eMaxHp[0] = 300f
        sim.eDissolve[0] = 0f

        // Very fast bolt moving 6.5 units in a single 1/30s frame straight across z=18f
        sim.pActive[0] = true
        sim.pFriendly[0] = true
        sim.pX[0] = 0f
        sim.pY[0] = 1.25f
        sim.pZ[0] = 21.0f
        sim.pVx[0] = 0f
        sim.pVy[0] = 0f
        sim.pVz[0] = -195f
        sim.pLife[0] = 1.0f
        sim.pDmg[0] = 85f
        sim.pPierce[0] = 0
        sim.pRadius[0] = 0.25f
        sim.pLastHit[0] = -1

        sim.step(1f / 30f)

        assertTrue("Swept projectile segment should catch fast bolt passing through enemy (hp=${sim.eHp[0]})", sim.eHp[0] < 300f)
    }

    @Test
    fun triggerPullRecoilSpringAndAimConvergenceBehaveAccurately() {
        val sim = newSim(weapon = WeaponDef.BLOOD_MORTAR)
        sim.yaw = 0f
        sim.pitch = 0f

        // Place target enemy along -Z crosshair ray at distance ~8.0 units from camera
        sim.eActive[0] = true
        sim.eKind[0] = EnemyKind.JUGGERNAUT.id
        sim.eX[0] = sim.px
        sim.eZ[0] = sim.pz - 8.5f
        sim.eY[0] = sim.py + GameSimulation.PLAYER_EYE_HEIGHT
        sim.eHp[0] = 500f
        sim.eMaxHp[0] = 500f
        sim.eDissolve[0] = 0f

        val aimDist = sim.computeAimDistance(sim.camX, sim.camY, sim.camZ, 0f, 0f, -1f)
        assertTrue(
            "computeAimDistance should converge near enemy surface (~7.0m, was $aimDist)",
            aimDist in 5.5f..8.2f
        )

        sim.input.firing = true
        sim.step(1f / 60f)

        assertTrue("Firing should snap weaponTriggerPull upward", sim.weaponTriggerPull > 0.7f)
        assertTrue("Firing should snap bolt carrier backward", sim.weaponBoltSlide > 0.75f)
        assertTrue("Firing should ignite breech chamber glow", sim.weaponChamberGlow > 0.80f)
        assertTrue("Firing heavy weapon should kick recoilPitchOffset upward", sim.recoilPitchOffset > 0.01f)
        assertTrue("Heavy camera pitch recoil must remain moderate for touch aim", sim.recoilPitchOffset <= 0.075f)
        assertTrue("Firing should apply crisp micro camera roll kick", abs(sim.recoilRollOffset) > 0.002f)
        assertTrue("camPitch should include recoilPitchOffset while raw pitch stays unbiased", sim.camPitch > sim.pitch)

        // Release fire and let spring recover over ~0.45s
        sim.input.firing = false
        for (k in 0 until 27) {
            sim.step(1f / 60f)
        }
        assertEquals(0f, sim.weaponTriggerPull, 0.01f)
        assertEquals(0f, sim.weaponBoltSlide, 0.01f)
        assertTrue("Chamber glow should cool toward rest", sim.weaponChamberGlow < 0.05f)
        assertTrue("recoilPitchOffset should spring back toward rest", sim.recoilPitchOffset < 0.005f)
        assertTrue("recoilRollOffset should spring back toward rest", abs(sim.recoilRollOffset) < 0.003f)
    }

    @Test
    fun dashWeaponTiltReactsToDashAndRecovers() {
        val sim = newSim()
        sim.yaw = 0f
        sim.input.moveX = 1f
        sim.input.dashPressed = true
        for (k in 0 until 4) {
            sim.step(1f / 60f)
            sim.input.dashPressed = false
        }
        assertTrue("Dashing right should cant weapon tilt cleanly", sim.dashWeaponTilt < -0.35f)

        sim.input.moveX = 0f
        for (k in 0 until 40) {
            sim.step(1f / 60f)
        }
        assertTrue("dashWeaponTilt should recover smoothly after dash ends", abs(sim.dashWeaponTilt) < 0.03f)
    }
}
