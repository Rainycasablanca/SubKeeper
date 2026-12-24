package com.subkeeper.app.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.awaitCancellation
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/** How the phone is held, relative to how it was held a moment ago. In degrees around the vertical and the horizontal axis. */
@Stable
class Tilt(context: Context) : SensorEventListener {
    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    val hasSensor get() = sensor != null

    var x by mutableFloatStateOf(0f)
        internal set
    var y by mutableFloatStateOf(0f)
        internal set

    private var restX = Float.NaN
    private var restY = 0f
    private var nowX = 0f
    private var nowY = 0f
    private var last = 0L

    /** Starting again makes the current way of holding the phone the new level. */
    fun start() {
        restX = Float.NaN
        x = 0f; y = 0f
        // 125 times a second: smooth on a 120 Hz screen.
        if (sensor != null) manager?.registerListener(this, sensor, 8_000)
    }

    fun stop() { if (sensor != null) manager?.unregisterListener(this) }

    override fun onSensorChanged(event: SensorEvent) {
        // Android reports the push of the ground, iOS the pull of the earth.
        val gx = -event.values[0] / SensorManager.GRAVITY_EARTH
        val gy = -event.values[1] / SensorManager.GRAVITY_EARTH
        if (restX.isNaN()) {
            restX = gx; restY = gy; nowX = gx; nowY = gy; last = event.timestamp
            return
        }
        val passed = ((event.timestamp - last) / 1e9f).coerceIn(0f, 0.1f)
        last = event.timestamp
        // The sensor trembles a little; the hand doesn't.
        val follow = 1 - exp(-passed * 22)
        nowX += (gx - nowX) * follow
        nowY += (gy - nowY) * follow
        // The resting position follows slowly, so any way of holding the phone becomes level again.
        val catchUp = 1 - exp(-passed * 0.72f)
        restX += (gx - restX) * catchUp
        restY += (gy - restY) * catchUp
        // In steps too small to see, so that a phone lying still causes no work at all.
        x = (((nowX - restX) * 62).coerceIn(-20f, 20f) * 20).roundToInt() / 20f
        y = (((nowY - restY) * 48).coerceIn(-14f, 14f) * 20).roundToInt() / 20f
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

/** Follows the phone while [isActive] and the app is in front. Without a sensor things sway gently, if [sways]. */
@Composable
fun rememberTilt(isActive: Boolean, sways: Boolean = false): Tilt {
    val context = LocalContext.current
    val tilt = remember { Tilt(context.applicationContext) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val reduceMotion = LocalReduceMotion.current
    val isSwaying by rememberUpdatedState(sways)
    LaunchedEffect(isActive, reduceMotion) {
        if (!isActive || reduceMotion) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (tilt.hasSensor) {
                tilt.start()
                try { awaitCancellation() } finally { tilt.stop() }
            } else if (isSwaying) {
                val began = withFrameNanos { it }
                while (true) withFrameNanos {
                    val time = (it - began) / 1e9f
                    tilt.x = sin(time * 0.9f) * 11
                    tilt.y = sin(time * 0.63f) * 6
                }
            }
        }
    }
    return tilt
}
