package fr.celian.mire.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import fr.celian.mire.guide.IDENTITY_ROTATION
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Follows how the phone is turned, to keep the target frame in place while you move. */
class OrientationTracker(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(SensorManager::class.java)
    private val sensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
        ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    private val _rotation = MutableStateFlow(IDENTITY_ROTATION)
    val rotation: StateFlow<FloatArray> = _rotation

    val available: Boolean get() = sensor != null

    fun start() {
        sensor?.let { sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val values = if (event.values.size > 4) event.values.copyOf(4) else event.values
        val matrix = FloatArray(9)
        SensorManager.getRotationMatrixFromVector(matrix, values)
        _rotation.value = matrix
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
