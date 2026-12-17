package com.example.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlin.math.abs

/**
 * Reads real device accelerometer tilt along the steering axis when Tilt Steering is enabled.
 * Uses a deadzone and low-pass filter for smooth cornering without jitter.
 */
@Composable
fun rememberTiltSteerInput(enabled: Boolean): State<Float> {
    val context = LocalContext.current
    val steerState = remember { mutableFloatStateOf(0f) }

    DisposableEffect(enabled, context) {
        if (!enabled) {
            steerState.floatValue = 0f
            return@DisposableEffect onDispose { }
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensorManager == null || accelerometer == null) {
            steerState.floatValue = 0f
            return@DisposableEffect onDispose { }
        }

        var smoothed = 0f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                // Portrait-held tilt: tilting left gives positive X, tilting right gives negative X
                val rawX = -event.values[0]
                val deadzone = 0.65f
                val normalized = if (abs(rawX) < deadzone) {
                    0f
                } else {
                    val shifted = if (rawX > 0f) rawX - deadzone else rawX + deadzone
                    (shifted / 4.2f).coerceIn(-1f, 1f)
                }
                smoothed += (normalized - smoothed) * 0.25f
                steerState.floatValue = smoothed
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_GAME)
        onDispose {
            sensorManager.unregisterListener(listener)
            steerState.floatValue = 0f
        }
    }

    return steerState
}
