package com.example

import com.example.ember.game.MomentumFlow
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.hypot

class MomentumFlowTest {
    @Test fun strafeAddsVelocityWithoutErasingForwardMomentum() {
        val v = floatArrayOf(8f, 0f)
        MomentumFlow.accelerate(v, 0f, 1f, 8.8f, 1f / 60f)
        assertEquals(8f, v[0], 0.001f)
        assertTrue(v[1] > 0f)
        assertTrue(hypot(v[0], v[1]) > 8f)
    }
    @Test fun analogStrengthIsPreservedAndNeutralCoasts() {
        val full = floatArrayOf(0f, 0f)
        val quarter = floatArrayOf(0f, 0f)
        MomentumFlow.accelerate(full, 1f, 0f, 8.8f, 1f / 60f)
        MomentumFlow.accelerate(quarter, .25f, 0f, 8.8f, 1f / 60f)
        assertTrue(quarter[0] in 0f..full[0] && quarter[0] < full[0] * .4f)
        val coast = floatArrayOf(5f, -3f)
        MomentumFlow.accelerate(coast, 0f, 0f, 8.8f, 1f / 60f)
        assertArrayEquals(floatArrayOf(5f, -3f), coast, .001f)
    }
    @Test fun capIsAppliedAfterDashAndOnEveryFrameEvenWithNoInput() {
        val v = floatArrayOf(24f, 0f)
        MomentumFlow.accelerate(v, 0f, 0f, 8.8f, 1f / 60f)
        assertTrue(hypot(v[0], v[1]) <= 8.8f * 1.65f + .001f)
        repeat(720) { i ->
            val a = i * .12
            MomentumFlow.accelerate(v, kotlin.math.cos(a).toFloat(), kotlin.math.sin(a).toFloat(), 18f, 0.016f)
            assertTrue(hypot(v[0], v[1]) <= 19.501f)
        }
        MomentumFlow.accelerate(v, Float.NaN, 1f, 8.8f, Float.NaN)
        assertTrue(v.all { it.isFinite() })
    }
}
