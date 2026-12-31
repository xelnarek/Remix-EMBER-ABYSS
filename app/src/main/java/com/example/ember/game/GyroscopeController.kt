package com.example.ember.game

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import kotlin.math.abs

class GyroscopeController(
    context: Context,
    private val sim: GameSimulation
) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val displayManager = appContext.getSystemService(DisplayManager::class.java)
    private val gyroSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    val hasGyro: Boolean = gyroSensor != null

    private var registered = false
    private var lastTimestampNs = 0L

    fun start() {
        val sm = sensorManager ?: return
        val sensor = gyroSensor ?: return
        if (registered) return
        lastTimestampNs = 0L
        registered = sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
    }

    fun stop() {
        if (!registered) return
        sensorManager?.unregisterListener(this)
        registered = false
        lastTimestampNs = 0L
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_GYROSCOPE) return
        if (!sim.settings.gyroEnabled || sim.mode != com.example.ember.model.GameMode.PLAYING) {
            lastTimestampNs = event.timestamp
            return
        }
        if (lastTimestampNs == 0L) {
            lastTimestampNs = event.timestamp
            return
        }
        val dt = ((event.timestamp - lastTimestampNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastTimestampNs = event.timestamp
        if (dt <= 0f) return

        val rawX = event.values[0]
        val rawY = event.values[1]
        val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0

        // Remap device angular velocity (rad/s) to screen yaw/pitch regardless of portrait/landscape orientation
        val (yawRate, pitchRate) = when (rotation) {
            Surface.ROTATION_90 -> -rawX to -rawY
            Surface.ROTATION_180 -> -rawY to rawX
            Surface.ROTATION_270 -> rawX to rawY
            else -> rawY to rawX
        }

        val deadzone = 0.015f
        val dy = if (abs(yawRate) > deadzone) yawRate else 0f
        val dp = if (abs(pitchRate) > deadzone) pitchRate else 0f
        if (dy == 0f && dp == 0f) return

        // Convert rad/s into same scale as touch drag deltas consumed by GameSimulation.fixedUpdate
        val scale = 215f * sim.settings.gyroSensitivity
        sim.input.pendingYawDelta += -dy * dt * scale
        sim.input.pendingPitchDelta += -dp * dt * scale
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
