package com.smartisax.browser.platform

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.WindowManager
import com.smartisax.browser.controls.ThemeHeadingContract

internal data class HeadingSensorSelection(
    val type: Int,
    val source: String,
    internal val token: Any,
)

interface HeadingSensorListener {
    fun onSensorChanged(sensorType: Int, values: FloatArray, accuracy: Int)
    fun onAccuracyChanged(accuracy: Int)
}

internal data class HeadingPlatformEvent(
    val sensor: Any?,
    val values: FloatArray,
    val accuracy: Int,
)

internal interface HeadingPlatformCallback {
    fun onSensorEvent(event: HeadingPlatformEvent?)
    fun onAccuracyEvent(sensor: Any?, accuracy: Int)
}

internal interface HeadingAndroidAccess {
    fun sensorManager(): Any?
    fun mainHandler(): Handler
    fun defaultSensor(manager: SensorManager, type: Int): Any?
    fun sensorType(sensor: Any): Int
    fun register(
        manager: SensorManager,
        callback: HeadingPlatformCallback,
        sensor: Any,
        delay: Int,
        handler: Handler,
    ): Boolean
    fun unregister(manager: SensorManager, callback: HeadingPlatformCallback)
    fun rotationMatrixFromVector(matrix: FloatArray, values: FloatArray)
    fun currentDisplayRotation(): Int
    fun remapCoordinateSystem(input: FloatArray, axisX: Int, axisY: Int, output: FloatArray): Boolean
    fun orientation(matrix: FloatArray, output: FloatArray)
}

internal class ContextHeadingAndroidAccess(context: Context) : HeadingAndroidAccess {
    private val context = context.applicationContext
    private var callback: HeadingPlatformCallback? = null
    private val platformListener: SensorEventListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            callback?.onSensorEvent(event?.let { HeadingPlatformEvent(it.sensor, it.values, it.accuracy) })
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
            callback?.onAccuracyEvent(sensor, accuracy)
        }
    }

    override fun sensorManager(): Any? =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager?

    override fun mainHandler(): Handler = Handler(Looper.getMainLooper())
    override fun defaultSensor(manager: SensorManager, type: Int): Any? = manager.getDefaultSensor(type)
    override fun sensorType(sensor: Any): Int = (sensor as Sensor).type

    override fun register(
        manager: SensorManager,
        callback: HeadingPlatformCallback,
        sensor: Any,
        delay: Int,
        handler: Handler,
    ): Boolean {
        this.callback = callback
        return manager.registerListener(platformListener, sensor as Sensor, delay, handler)
    }

    override fun unregister(manager: SensorManager, callback: HeadingPlatformCallback) {
        check(this.callback === callback)
        manager.unregisterListener(platformListener)
    }

    override fun rotationMatrixFromVector(matrix: FloatArray, values: FloatArray) =
        SensorManager.getRotationMatrixFromVector(matrix, values)

    @Suppress("DEPRECATION")
    override fun currentDisplayRotation(): Int {
        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager?
        return windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
    }

    override fun remapCoordinateSystem(
        input: FloatArray,
        axisX: Int,
        axisY: Int,
        output: FloatArray,
    ): Boolean = SensorManager.remapCoordinateSystem(input, axisX, axisY, output)

    override fun orientation(matrix: FloatArray, output: FloatArray) {
        SensorManager.getOrientation(matrix, output)
    }
}

internal interface HeadingSensorGateway {
    val hasSensorManager: Boolean
    fun selectSensor(): HeadingSensorSelection?
    fun register(selection: HeadingSensorSelection, listener: HeadingSensorListener): Boolean
    fun unregister()
    fun headingFromRotationVector(values: FloatArray): Float
}

internal class AndroidHeadingSensorGateway internal constructor(
    private val access: HeadingAndroidAccess,
) : HeadingSensorGateway {
    internal constructor(context: Context) : this(ContextHeadingAndroidAccess(context.applicationContext))

    private val sensorManager = access.sensorManager() as SensorManager?
    private val sensorHandler = access.mainHandler()
    private var listener: HeadingSensorListener? = null
    private val platformCallback = object : HeadingPlatformCallback {
        override fun onSensorEvent(event: HeadingPlatformEvent?) {
            val sensor = event?.sensor ?: return
            listener?.onSensorChanged(access.sensorType(sensor), event.values, event.accuracy)
        }

        override fun onAccuracyEvent(sensor: Any?, accuracy: Int) {
            listener?.onAccuracyChanged(accuracy)
        }
    }

    override val hasSensorManager: Boolean get() = sensorManager != null

    override fun selectSensor(): HeadingSensorSelection? {
        val manager = sensorManager ?: return null
        val candidates = listOf(
            Sensor.TYPE_ROTATION_VECTOR to ThemeHeadingContract.ROTATION_VECTOR_SOURCE,
            Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR to ThemeHeadingContract.GEOMAGNETIC_ROTATION_VECTOR_SOURCE,
            Sensor.TYPE_GAME_ROTATION_VECTOR to ThemeHeadingContract.GAME_ROTATION_VECTOR_SOURCE,
        )
        for ((type, source) in candidates) {
            val token = access.defaultSensor(manager, type) ?: continue
            return HeadingSensorSelection(type, source, token)
        }
        return null
    }

    override fun register(selection: HeadingSensorSelection, listener: HeadingSensorListener): Boolean {
        val manager = sensorManager ?: return false
        this.listener = listener
        return access.register(
            manager,
            platformCallback,
            selection.token,
            SensorManager.SENSOR_DELAY_UI,
            sensorHandler,
        )
    }

    override fun unregister() {
        sensorManager?.let { access.unregister(it, platformCallback) }
    }

    override fun headingFromRotationVector(values: FloatArray): Float {
        val rotationMatrix = FloatArray(9)
        val adjustedMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        access.rotationMatrixFromVector(rotationMatrix, values)
        val rotation = try {
            access.currentDisplayRotation()
        } catch (_: Exception) {
            Surface.ROTATION_0
        }
        val matrix = if (rotation == Surface.ROTATION_0) {
            rotationMatrix
        } else {
            val axes = when (rotation) {
                Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
            if (!access.remapCoordinateSystem(rotationMatrix, axes.first, axes.second, adjustedMatrix)) {
                return Float.NaN
            }
            adjustedMatrix
        }
        access.orientation(matrix, orientation)
        return ThemeHeadingContract.normalizeHeading(Math.toDegrees(orientation[0].toDouble()).toFloat())
    }
}
