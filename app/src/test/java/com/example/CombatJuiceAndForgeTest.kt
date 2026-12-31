package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ember.audio.AudioEngine3D
import com.example.ember.data.ProfileStore
import com.example.ember.game.GameSimulation
import com.example.ember.model.ArenaLayout
import com.example.ember.model.ForgedRune
import com.example.ember.model.GameSettings
import com.example.ember.model.WeaponSkin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CombatJuiceAndForgeTest {

    @Test
    fun debrisBurstSpawnsBoneBloodIronAndBouncesOffGround() {
        val sim = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        sim.settings = GameSettings()
        sim.startRun(instant = true)

        sim.spawnDebrisBurst(x = 12f, y = 0.25f, z = 12f, count = 6, kind = 2, speed = 2.0f)
        var boneIndex = -1
        for (i in 96 until GameSimulation.MAX_PARTICLES) {
            if (sim.ptActive[i] && sim.ptKind[i].toInt() == 2) {
                boneIndex = i
                // Force downward impact into floor so bounce triggers deterministically
                sim.ptY[i] = ArenaLayout.groundHeightAt(sim.ptX[i], sim.ptZ[i]) + 0.02f
                sim.ptVy[i] = -6.0f
                break
            }
        }
        assertTrue("Expected bone shard particle to spawn", boneIndex >= 96)

        sim.step(1f / 30f)
        assertTrue("Bone shard should rebound upward on ground contact", sim.ptVy[boneIndex] > 0f)
    }

    @Test
    fun simpleMobileControlsFlagPropagatesToSnapshotAndEnablesAutoFire() {
        val sim = GameSimulation(audio = AudioEngine3D(), onRunFinished = {})
        sim.settings = GameSettings(autoFire = false, aimAssist = false, simpleMobileControls = true)
        sim.startRun(instant = true)

        val snap = sim.buildSnapshot(60, false)
        assertTrue(snap.simpleMobileControls)
        assertTrue("Simple mobile mode should force auto-fire active", snap.autoFireEnabled)
    }

    @Test
    fun profileStorePurchasesAndPersistsWeaponSkinsRunesAndMobileControls() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = ProfileStore(ctx)
        val initial = store.loadOrDetect().copy(ashShards = 500)
        assertTrue(initial.ownsWeaponSkin(WeaponSkin.BLACKENED_IRON))
        assertFalse(initial.ownsWeaponSkin(WeaponSkin.COAGULATED_BLOOD))

        val afterSkin = store.purchaseWeaponSkin(initial, WeaponSkin.COAGULATED_BLOOD).getOrThrow()
        assertEquals(500 - WeaponSkin.COAGULATED_BLOOD.cost, afterSkin.ashShards)
        assertTrue(afterSkin.ownsWeaponSkin(WeaponSkin.COAGULATED_BLOOD))
        assertEquals(WeaponSkin.COAGULATED_BLOOD.name, afterSkin.settings.selectedWeaponSkin)

        val afterRune = store.forgeRune(afterSkin, ForgedRune.BLOOD_LANCE).getOrThrow()
        assertEquals(afterSkin.ashShards - ForgedRune.BLOOD_LANCE.cost, afterRune.ashShards)
        assertTrue(afterRune.isRuneForged(ForgedRune.BLOOD_LANCE))

        val withSimple = afterRune.copy(settings = afterRune.settings.copy(simpleMobileControls = true, momentumFlow = false))
        store.save(withSimple, keepBackup = false)

        val reloaded = store.loadOrDetect()
        assertTrue(reloaded.ownsWeaponSkin(WeaponSkin.COAGULATED_BLOOD))
        assertEquals(WeaponSkin.COAGULATED_BLOOD.name, reloaded.settings.selectedWeaponSkin)
        assertTrue(reloaded.isRuneForged(ForgedRune.BLOOD_LANCE))
        assertTrue(reloaded.settings.simpleMobileControls)
        assertFalse("Momentum Flow preference survives profile reload", reloaded.settings.momentumFlow)
    }
}
