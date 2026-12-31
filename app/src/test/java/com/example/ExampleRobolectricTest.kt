package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ember.data.ProfileStore
import com.example.ember.model.GameSettings
import com.example.ember.model.PlayerClass
import com.example.ember.model.UserProfile
import com.example.ember.model.WeaponDef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun `profile store preserves narrator and weapon loadout`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ProfileStore(context)
        val profile = UserProfile(
            settings = GameSettings(
                selectedClass = PlayerClass.CANTOR,
                selectedWeaponId = WeaponDef.BLOOD_MORTAR.id,
                narratorEnabled = false,
                difficulty = com.example.ember.model.DifficultyTier.ABYSSAL
            ),
            ashShards = 250
        )
        val code = store.exportEmber1(profile)
        val imported = store.importEmber1(code).getOrThrow()
        assertEquals(PlayerClass.CANTOR, imported.settings.selectedClass)
        assertEquals(WeaponDef.BLOOD_MORTAR.id, imported.settings.selectedWeaponId)
        assertEquals(false, imported.settings.narratorEnabled)
        assertEquals(com.example.ember.model.DifficultyTier.ABYSSAL, imported.settings.difficulty)
        assertEquals(250, imported.ashShards)
    }

    @Test
    fun `profile store tracks discovered artifacts across runs and export`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ProfileStore(context)
        val initial = UserProfile()
        val result = com.example.ember.model.RunResult(
            timeSec = 95f,
            previousBestSec = 0f,
            isNewPb = true,
            kills = 48,
            elitesKilled = 3,
            bossesKilled = 0,
            maxStreak = 12,
            waveReached = 4,
            eliteSeed = 777L,
            playerClass = PlayerClass.REAPER,
            arena = com.example.ember.model.ArenaType.CATHEDRAL,
            perfectDashes = 3,
            parries = 2,
            weaponUsed = WeaponDef.SAWED_REAPER.title,
            artifactsCollected = listOf(
                com.example.ember.model.Artifact.BASALT_HEART.title,
                com.example.ember.model.Artifact.STORM_EYE.title
            )
        )
        val updated = store.recordRun(initial, result)
        assertTrue(updated.isArtifactDiscovered(com.example.ember.model.Artifact.BASALT_HEART))
        assertTrue(updated.isArtifactDiscovered(com.example.ember.model.Artifact.STORM_EYE))
        assertTrue(!updated.isArtifactDiscovered(com.example.ember.model.Artifact.BLOOD_CHALICE))

        val exported = store.exportEmber1(updated)
        val roundTripped = store.importEmber1(exported).getOrThrow()
        assertTrue(roundTripped.isArtifactDiscovered(com.example.ember.model.Artifact.BASALT_HEART))
        assertTrue(roundTripped.isArtifactDiscovered(com.example.ember.model.Artifact.STORM_EYE))
    }
}
