package com.kokomasoft.mongle.platform

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.Surface

/** 방에 깊이를 주는 기울기와, 접히는 폰이 접힌 각도. 화면이 보일 때만 듣는다. */
class Motion(context: Context) {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val display: Display? = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
    private var ear: SensorEventListener? = null

    fun listen(gravity: (Float, Float) -> Unit, fold: (Float) -> Unit) {
        stop()
        val e = object : SensorEventListener {
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            override fun onSensorChanged(e: SensorEvent) {
                if (Build.VERSION.SDK_INT >= 30 && e.sensor.type == Sensor.TYPE_HINGE_ANGLE) { fold(e.values[0]); return }
                val ax = e.values[0]; val ay = e.values[1]
                @Suppress("DEPRECATION")
                when (display?.rotation) {
                    Surface.ROTATION_90 -> gravity(-ay, ax)
                    Surface.ROTATION_180 -> gravity(-ax, -ay)
                    Surface.ROTATION_270 -> gravity(ay, -ax)
                    else -> gravity(ax, ay)
                }
            }
        }
        ear = e
        (sensors.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER))?.let { sensors.registerListener(e, it, SensorManager.SENSOR_DELAY_GAME) }
        if (Build.VERSION.SDK_INT >= 30) sensors.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE)?.let { sensors.registerListener(e, it, SensorManager.SENSOR_DELAY_UI) }
    }

    fun stop() { ear?.let(sensors::unregisterListener); ear = null }
}
