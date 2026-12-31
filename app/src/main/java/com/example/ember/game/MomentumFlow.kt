package com.example.ember.game

import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.max

/**
 * Hybrid air control, ported from the desktop momentum rules. Ground motion,
 * jump, dash and arena collision remain authoritative in GameSimulation.
 * Unlike a digital keyboard, stick strength scales requested acceleration.
 */
object MomentumFlow {
    fun accelerate(v: FloatArray, wishX: Float, wishZ: Float, speed: Float, dt: Float) {
        if (!speed.isFinite() || speed <= 0f || !dt.isFinite() || dt <= 0f) return
        if (!v[0].isFinite()) v[0] = 0f
        if (!v[1].isFinite()) v[1] = 0f
        if (wishX.isFinite() && wishZ.isFinite()) {
            val len = hypot(wishX, wishZ)
            if (len >= .001f && len.isFinite()) {
                val x = wishX / len
                val z = wishZ / len
                val desired = min(speed * .28f, 4f) * len.coerceAtMost(1f)
                val add = desired - (v[0] * x + v[1] * z)
                if (add > 0f) {
                    val accel = min(add, 14.2f * desired * dt.coerceAtMost(.05f))
                    v[0] += x * accel
                    v[1] += z * accel
                }
            }
        }
        // Never allow the air-strafe path to amplify the dedicated dash burst.
        val cap = max(speed, min(19.5f, speed * 1.65f))
        val mag = hypot(v[0], v[1])
        if (mag > cap) {
            v[0] *= cap / mag
            v[1] *= cap / mag
        }
    }
}
