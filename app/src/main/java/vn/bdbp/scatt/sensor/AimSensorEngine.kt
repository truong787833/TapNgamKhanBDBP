package vn.bdbp.scatt.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

data class AimSample(
    val yawDeg: Float,
    val pitchDeg: Float,
    val rollDeg: Float,
    val vibrationMag: Float,
    val timestampMs: Long
)

class AimSensorEngine(
    context: Context,
    private val onSample: (AimSample) -> Unit,
    private val onTriggerImpulse: (Long) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val rotationSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    private val linearAccelSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)

    private val rawAccelSensor: Sensor? =
        if (linearAccelSensor == null) sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) else null

    private val gravitySensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    val hasGyroFusion: Boolean get() = rotationSensor != null

    private var r0Matrix: FloatArray? = null
    private val rCurMatrix = FloatArray(9)
    private val angleChange = FloatArray(3)
    private var zeroPending = true

    private var filteredYaw = 0f
    private var filteredPitch = 0f
    private var currentRollDeg = 0f
    private var currentVibration = 0f

    private val accelGravity = FloatArray(3)
    private var accelInitialized = false

    @Volatile
    var autoTriggerEnabled: Boolean = false

    @Volatile
    var triggerSensitivity: Float = 0.55f // 0f (thấp) -> 1f (cao)

    private var lastTriggerMs = 0L
    private var isRunning = false

    fun start() {
        if (isRunning) return
        isRunning = true
        rotationSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        linearAccelSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        rawAccelSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        gravitySensor?.let {
            if (it != rawAccelSensor) {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
        }
    }

    fun stop() {
        if (!isRunning) return
        isRunning = false
        sensorManager.unregisterListener(this)
    }

    fun calibrateZero() {
        zeroPending = true
        filteredYaw = 0f
        filteredPitch = 0f
    }

    override fun onSensorChanged(event: SensorEvent) {
        val nowMs = System.currentTimeMillis()
        when (event.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR, Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rCurMatrix, event.values)
                if (zeroPending || r0Matrix == null) {
                    r0Matrix = rCurMatrix.copyOf()
                    zeroPending = false
                    filteredYaw = 0f
                    filteredPitch = 0f
                }
                val r0 = r0Matrix ?: return
                SensorManager.getAngleChange(angleChange, rCurMatrix, r0)
                val rawYawDeg = Math.toDegrees(angleChange[0].toDouble()).toFloat()
                val rawPitchDeg = Math.toDegrees(angleChange[1].toDouble()).toFloat()

                // Low-pass filter nhẹ: mượt khi ngắm, vẫn giữ độ nhạy giật cò
                val alpha = 0.32f
                filteredYaw += alpha * (rawYawDeg - filteredYaw)
                filteredPitch += alpha * (rawPitchDeg - filteredPitch)

                onSample(
                    AimSample(
                        yawDeg = filteredYaw,
                        pitchDeg = filteredPitch,
                        rollDeg = currentRollDeg,
                        vibrationMag = currentVibration,
                        timestampMs = nowMs
                    )
                )
            }

            Sensor.TYPE_LINEAR_ACCELERATION -> {
                val mag = hypot(
                    event.values[0].toDouble(),
                    hypot(event.values[1].toDouble(), event.values[2].toDouble())
                ).toFloat()
                currentVibration = mag
                checkTriggerImpulse(mag, nowMs)
            }

            Sensor.TYPE_ACCELEROMETER -> {
                if (!accelInitialized) {
                    accelGravity[0] = event.values[0]
                    accelGravity[1] = event.values[1]
                    accelGravity[2] = event.values[2]
                    accelInitialized = true
                } else {
                    val a = 0.85f
                    accelGravity[0] = a * accelGravity[0] + (1 - a) * event.values[0]
                    accelGravity[1] = a * accelGravity[1] + (1 - a) * event.values[1]
                    accelGravity[2] = a * accelGravity[2] + (1 - a) * event.values[2]
                }
                updateRollFromGravity(accelGravity[0], accelGravity[1], accelGravity[2])

                if (linearAccelSensor == null) {
                    val lx = event.values[0] - accelGravity[0]
                    val ly = event.values[1] - accelGravity[1]
                    val lz = event.values[2] - accelGravity[2]
                    val mag = sqrt((lx * lx + ly * ly + lz * lz).toDouble()).toFloat()
                    currentVibration = mag
                    checkTriggerImpulse(mag, nowMs)
                }
            }

            Sensor.TYPE_GRAVITY -> {
                updateRollFromGravity(event.values[0], event.values[1], event.values[2])
            }
        }
    }

    private fun updateRollFromGravity(gx: Float, gy: Float, gz: Float) {
        // Khi cầm/gắn điện thoại dựng dọc hoặc nghiêng nhẹ: gx đo nghiêng trái/phải
        val denom = hypot(gy.toDouble(), gz.toDouble()).toFloat().coerceAtLeast(0.1f)
        val rollRad = atan2(-gx.toDouble(), denom.toDouble())
        val deg = Math.toDegrees(rollRad).toFloat()
        currentRollDeg = currentRollDeg * 0.7f + deg * 0.3f
    }

    private fun checkTriggerImpulse(mag: Float, nowMs: Long) {
        if (!autoTriggerEnabled) return
        // Ngưỡng từ 6.5 m/s² (nhạy thấp) đến 1.8 m/s² (nhạy cao)
        val threshold = 6.5f - triggerSensitivity.coerceIn(0f, 1f) * 4.7f
        if (mag >= threshold && (nowMs - lastTriggerMs) > 900L) {
            lastTriggerMs = nowMs
            onTriggerImpulse(nowMs)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
