package com.example

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.ember.game.GameInput
import com.example.ember.model.GameMode
import com.example.ember.model.HudSnapshot
import com.example.ember.ui.CombatHud
import com.example.ui.theme.EmberAbyssTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CombatHudLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun compactAndStandardActionButtonsMeetTouchTargetsNeverOverlapAndTriggerInputs() {
        val input = GameInput()
        var paused = false
        var autoToggled = false
        var buildOpened = false

        val snap = HudSnapshot(
            mode = GameMode.PLAYING,
            timeSec = 42.5f,
            wave = 3,
            gems = 18,
            shield = 2f,
            maxShield = 3f,
            sanity = 74f,
            ultCharge = 1f,
            bellCharge = 1f,
            dashCharge = 1f,
            altFireCharge = 0.55f,
            autoFireEnabled = false,
            compactHud = true,
            bossActive = true,
            bossName = "ARCHONT POPIOŁÓW",
            bossHpRatio = 0.65f,
            stageObjectiveText = "PRZETRWAJ 3 FALE"
        )

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            EmberAbyssTheme {
                CombatHud(
                    snap = snap,
                    input = input,
                    onToggleAutoFire = { autoToggled = true },
                    onPause = { paused = true },
                    onOpenBuild = { buildOpened = true }
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        val allTags = listOf(
            "move_thumbstick",
            "fire_button",
            "dash_button",
            "jump_button",
            "bell_button",
            "ult_button",
            "alt_fire_button",
            "pause_button",
            "hud_build_button",
            "hud_autofire_toggle",
            "sanity_hud_plaque",
            "tactical_minimap"
        )
        allTags.forEach { tag ->
            composeRule.onNodeWithTag(tag).assertIsDisplayed()
        }

        val minTouchPx = with(composeRule.density) { 47.5.dp.toPx() }
        val actionTags = listOf(
            "fire_button",
            "dash_button",
            "jump_button",
            "bell_button",
            "ult_button",
            "alt_fire_button"
        )
        val rects = mutableMapOf<String, Rect>()
        for (tag in actionTags + listOf("pause_button", "hud_build_button", "hud_autofire_toggle")) {
            val bounds = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            assertTrue("$tag width (${bounds.width}) must be >= 48dp", bounds.width >= minTouchPx)
            assertTrue("$tag height (${bounds.height}) must be >= 48dp", bounds.height >= minTouchPx)
            if (tag in actionTags) rects[tag] = bounds
        }

        // Verify zero pairwise overlap among the 6 bottom-right combat buttons
        for (i in actionTags.indices) {
            for (j in (i + 1) until actionTags.size) {
                val a = rects.getValue(actionTags[i])
                val b = rects.getValue(actionTags[j])
                val overlapX = a.left < b.right - 1f && a.right > b.left + 1f
                val overlapY = a.top < b.bottom - 1f && a.bottom > b.top + 1f
                assertFalse(
                    "Combat buttons ${actionTags[i]} and ${actionTags[j]} must not overlap ($a vs $b)",
                    overlapX && overlapY
                )
            }
        }

        // Verify clicks trigger inputs and callbacks
        composeRule.onNodeWithTag("dash_button").performClick()
        composeRule.onNodeWithTag("jump_button").performClick()
        composeRule.onNodeWithTag("bell_button").performClick()
        composeRule.onNodeWithTag("ult_button").performClick()
        composeRule.onNodeWithTag("alt_fire_button").performClick()
        composeRule.onNodeWithTag("pause_button").performClick()
        composeRule.onNodeWithTag("hud_autofire_toggle").performClick()
        composeRule.onNodeWithTag("hud_build_button").performClick()
        composeRule.mainClock.advanceTimeByFrame()

        assertTrue(input.dashPressed)
        assertTrue(input.jumpPressed)
        assertTrue(input.bellPressed)
        assertTrue(input.ultPressed)
        assertTrue(input.altFirePressed)
        assertTrue(paused)
        assertTrue(autoToggled)
        assertTrue(buildOpened)
    }

    @Test
    fun autoFireMinimizedFireButtonStillHas48DpTargetAndNoOverlap() {
        val input = GameInput()
        val snap = HudSnapshot(
            mode = GameMode.PLAYING,
            autoFireEnabled = true,
            compactHud = true,
            simpleMobileControls = false
        )

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            EmberAbyssTheme {
                CombatHud(
                    snap = snap,
                    input = input,
                    onToggleAutoFire = {},
                    onPause = {},
                    onOpenBuild = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        val minTouchPx = with(composeRule.density) { 47.5.dp.toPx() }
        val actionTags = listOf(
            "fire_button",
            "dash_button",
            "jump_button",
            "bell_button",
            "ult_button",
            "alt_fire_button"
        )
        val rects = actionTags.associateWith { tag ->
            val bounds = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            assertTrue("$tag width must be >= 48dp", bounds.width >= minTouchPx)
            assertTrue("$tag height must be >= 48dp", bounds.height >= minTouchPx)
            bounds
        }

        for (i in actionTags.indices) {
            for (j in (i + 1) until actionTags.size) {
                val a = rects.getValue(actionTags[i])
                val b = rects.getValue(actionTags[j])
                val overlapX = a.left < b.right - 1f && a.right > b.left + 1f
                val overlapY = a.top < b.bottom - 1f && a.bottom > b.top + 1f
                assertFalse(
                    "AutoFire compact buttons ${actionTags[i]} and ${actionTags[j]} must not overlap",
                    overlapX && overlapY
                )
            }
        }
    }
}
