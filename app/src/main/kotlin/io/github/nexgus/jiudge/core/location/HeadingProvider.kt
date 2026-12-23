package io.github.nexgus.jiudge.core.location

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 以旋轉向量感測器提供手機朝向的方向 (PIS §4.2.8, §5.1). 朝向指畫面上緣所指的方向, 隨畫面方向換算.
 *
 * 地磁偏角依 [GpsSource] 最近的位置計算, 尚無位置時不換算.
 */
class HeadingProvider(
    context: Context,
) {
    private val sensorManager = context.applicationContext.getSystemService(SensorManager::class.java)
    private val sensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val displayManager = context.applicationContext.getSystemService(DisplayManager::class.java)

    private val rotationMatrix = FloatArray(9)
    private val orientation = FloatArray(3)
    private var magneticHeading: Float? = null

    /** 感測器只回報精度等級時使用的誤差. */
    private var statusAccuracyDeg: Float? = null
    private var declinationFix: LocationFix? = null
    private var declinationDeg = 0f

    private val mutableHeading = MutableStateFlow<Float?>(null)
    private val mutableAccuracy = MutableStateFlow<Float?>(null)

    val hasCompass: Boolean get() = sensor != null

    /** 手機朝向的真北方位角, 度. */
    val heading: StateFlow<Float?> = mutableHeading.asStateFlow()

    /** 朝向的誤差, 度. 手機沒有任何估計值時為 null. */
    val headingAccuracyDeg: StateFlow<Float?> = mutableAccuracy.asStateFlow()

    private val listener =
        object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) = onRotation(event.values)

            override fun onAccuracyChanged(
                sensor: Sensor?,
                accuracy: Int,
            ) {
                statusAccuracyDeg = statusAccuracy(accuracy)
            }
        }

    fun start() {
        val target = sensor ?: return
        sensorManager.registerListener(listener, target, SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        sensorManager.unregisterListener(listener)
        magneticHeading = null
        statusAccuracyDeg = null
        mutableHeading.value = null
        mutableAccuracy.value = null
    }

    private fun onRotation(values: FloatArray) {
        SensorManager.getRotationMatrixFromVector(rotationMatrix, values)
        SensorManager.getOrientation(rotationMatrix, orientation)
        val deviceAzimuth = Math.toDegrees(orientation[0].toDouble()).toFloat()
        val smoothed = smoothHeading(magneticHeading, deviceAzimuth + displayRotationDeg())
        magneticHeading = smoothed
        mutableHeading.value = normalizeDegrees(smoothed + declination())

        // values[4] 為誤差的估計值, 單位為弧度; 部分手機沒有此項, 暫時無法估計時為 -1.
        val reported = values.getOrNull(4)?.takeIf { it >= 0f }
        val accuracy = reported?.let { Math.toDegrees(it.toDouble()).toFloat() } ?: statusAccuracyDeg
        mutableAccuracy.value = accuracy?.let { smoothAccuracy(mutableAccuracy.value, it) }
    }

    private fun displayRotationDeg(): Float =
        when (displayManager.getDisplay(Display.DEFAULT_DISPLAY)?.rotation) {
            Surface.ROTATION_90 -> 90f
            Surface.ROTATION_180 -> 180f
            Surface.ROTATION_270 -> 270f
            else -> 0f
        }

    private fun declination(): Float {
        val fix = GpsSource.fix.value ?: return declinationDeg
        if (fix !== declinationFix) {
            declinationFix = fix
            declinationDeg =
                GeomagneticField(
                    fix.lat.toFloat(),
                    fix.lon.toFloat(),
                    fix.altitudeM?.toFloat() ?: 0f,
                    fix.timeMs,
                ).declination
        }
        return declinationDeg
    }

    private fun statusAccuracy(accuracy: Int): Float =
        when (accuracy) {
            SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> 15f
            SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> 30f
            SensorManager.SENSOR_STATUS_ACCURACY_LOW -> 45f
            else -> 55f
        }
}
