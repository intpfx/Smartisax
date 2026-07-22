package com.smartisax.browser.platform

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.view.Surface
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class HeadingSensorGatewayTest {
    private val application = ApplicationProvider.getApplicationContext<Context>()
    private val sensorManager = application.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private class RecordingHeadingAndroidAccess(var managerService: Any?) : HeadingAndroidAccess {
        val rotationToken = Any(); val geomagneticToken = Any(); val gameToken = Any()
        val sensors = mutableMapOf<Int, Any>(); val requestedTypes = mutableListOf<Int>(); val calls = mutableListOf<String>()
        var createdHandler: Handler? = null; var managerRequests = 0; var handlerRequests = 0; var registerResult = true
        var registeredSensor: Any? = null; var registeredDelay: Int? = null; var registeredHandler: Handler? = null
        var callback: HeadingPlatformCallback? = null; var unregisteredCallback: HeadingPlatformCallback? = null
        var rotation = Surface.ROTATION_0; var rotationFailure: RuntimeException? = null; var remapResult = true
        var lastAxes: Pair<Int, Int>? = null; var remapCallsForLastConversion = 0; var orientationRadians = 0f
        fun withRotationVector() = apply { sensors[Sensor.TYPE_ROTATION_VECTOR] = rotationToken }
        override fun sensorManager(): Any? = managerService.also { calls += "manager"; managerRequests += 1 }
        override fun mainHandler(): Handler = Handler(Looper.getMainLooper()).also {
            createdHandler = it; calls += "handler"; handlerRequests += 1
        }
        override fun defaultSensor(manager: SensorManager, type: Int): Any? {
            assertSame(managerService, manager); requestedTypes += type; return sensors[type]
        }
        override fun sensorType(sensor: Any): Int = sensors.entries.single { it.value === sensor }.key
        override fun register(manager: SensorManager, callback: HeadingPlatformCallback, sensor: Any, delay: Int, handler: Handler): Boolean {
            assertSame(managerService, manager); this.callback = callback; registeredSensor = sensor
            registeredDelay = delay; registeredHandler = handler; return registerResult
        }
        override fun unregister(manager: SensorManager, callback: HeadingPlatformCallback) {
            assertSame(managerService, manager); unregisteredCallback = callback
        }
        override fun rotationMatrixFromVector(matrix: FloatArray, values: FloatArray) {
            remapCallsForLastConversion = 0; matrix[0] = 1f; matrix[4] = 1f; matrix[8] = 1f
        }
        override fun currentDisplayRotation(): Int { rotationFailure?.let { throw it }; return rotation }
        override fun remapCoordinateSystem(input: FloatArray, axisX: Int, axisY: Int, output: FloatArray): Boolean {
            remapCallsForLastConversion += 1; lastAxes = axisX to axisY; input.copyInto(output); return remapResult
        }
        override fun orientation(matrix: FloatArray, output: FloatArray) { output[0] = orientationRadians }
    }

    private class RecordingHeadingListener : HeadingSensorListener {
        var sampleCount = 0; var lastSensorType: Int? = null; var lastValues: FloatArray? = null; var lastAccuracy: Int? = null
        val accuracies = mutableListOf<Int>()
        override fun onSensorChanged(sensorType: Int, values: FloatArray, accuracy: Int) {
            sampleCount += 1; lastSensorType = sensorType; lastValues = values; lastAccuracy = accuracy
        }
        override fun onAccuracyChanged(accuracy: Int) { accuracies += accuracy }
    }

    @Test fun constructorCachesManagerThenMainHandlerExactlyOnce() {
        val access = RecordingHeadingAndroidAccess(sensorManager); AndroidHeadingSensorGateway(access)
        assertEquals(listOf("manager", "handler"), access.calls); assertEquals(1, access.managerRequests); assertEquals(1, access.handlerRequests)
        assertSame(Looper.getMainLooper(), access.createdHandler!!.looper)
        val missing = RecordingHeadingAndroidAccess(null); val missingGateway = AndroidHeadingSensorGateway(missing)
        assertFalse(missingGateway.hasSensorManager); assertEquals(listOf("manager", "handler"), missing.calls)
    }

    @Test fun wrongManagerServiceTypeFailsBeforeHandlerConstruction() {
        val access = RecordingHeadingAndroidAccess(Any())
        assertThrows(ClassCastException::class.java) { AndroidHeadingSensorGateway(access) }
        assertEquals(listOf("manager"), access.calls); assertEquals(1, access.managerRequests); assertEquals(0, access.handlerRequests); assertNull(access.createdHandler)
    }

    @Test fun selectsExactSensorOrderAndRegistersExactTokenOnMainHandler() {
        val access = RecordingHeadingAndroidAccess(sensorManager).apply { sensors[Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR] = geomagneticToken }
        val gateway = AndroidHeadingSensorGateway(access); val selection = requireNotNull(gateway.selectSensor())
        assertEquals(listOf(Sensor.TYPE_ROTATION_VECTOR, Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR), access.requestedTypes)
        assertSame(access.geomagneticToken, selection.token); assertTrue(gateway.register(selection, RecordingHeadingListener()))
        assertSame(selection.token, access.registeredSensor); assertEquals(SensorManager.SENSOR_DELAY_UI, access.registeredDelay)
        assertSame(Looper.getMainLooper(), access.registeredHandler!!.looper)
    }

    @Test fun nullEventAndNullSensorAreIgnoredButAccuracyRemainsUnfiltered() {
        val access = RecordingHeadingAndroidAccess(sensorManager).withRotationVector(); val listener = RecordingHeadingListener()
        val gateway = AndroidHeadingSensorGateway(access); gateway.register(requireNotNull(gateway.selectSensor()), listener)
        access.callback!!.onSensorEvent(null); access.callback!!.onSensorEvent(HeadingPlatformEvent(null, floatArrayOf(1f), 2))
        assertEquals(0, listener.sampleCount); access.callback!!.onAccuracyEvent(null, 3); assertEquals(listOf(3), listener.accuracies)
    }

    @Test fun rotationAxesAndRemapFailureAreExact() {
        val access = RecordingHeadingAndroidAccess(sensorManager); val gateway = AndroidHeadingSensorGateway(access)
        mapOf(
            Surface.ROTATION_90 to (SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X),
            Surface.ROTATION_180 to (SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y),
            Surface.ROTATION_270 to (SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X),
        ).forEach { (rotation, axes) -> access.rotation = rotation; gateway.headingFromRotationVector(floatArrayOf(1f)); assertEquals(axes, access.lastAxes) }
        access.rotationFailure = IllegalStateException("display"); gateway.headingFromRotationVector(floatArrayOf(1f)); assertEquals(0, access.remapCallsForLastConversion)
        access.rotationFailure = null; access.rotation = Surface.ROTATION_90; access.remapResult = false
        assertTrue(gateway.headingFromRotationVector(floatArrayOf(1f)).isNaN())
    }

    @Test fun allSelectionFallbacksKeepSourcesAndCachedManager() {
        data class Case(val sensors: Map<Int, Any>, val type: Int?, val source: String?)
        val probe = RecordingHeadingAndroidAccess(sensorManager)
        listOf(
            Case(mapOf(Sensor.TYPE_ROTATION_VECTOR to probe.rotationToken), Sensor.TYPE_ROTATION_VECTOR, "rotation_vector"),
            Case(mapOf(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR to probe.geomagneticToken), Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR, "geomagnetic_rotation_vector"),
            Case(mapOf(Sensor.TYPE_GAME_ROTATION_VECTOR to probe.gameToken), Sensor.TYPE_GAME_ROTATION_VECTOR, "game_rotation_vector"),
            Case(emptyMap(), null, null),
        ).forEach { case ->
            val access = RecordingHeadingAndroidAccess(sensorManager).apply { sensors.putAll(case.sensors) }
            val gateway = AndroidHeadingSensorGateway(access); val first = gateway.selectSensor(); gateway.selectSensor()
            assertEquals(case.type, first?.type); assertEquals(case.source, first?.source); assertEquals(1, access.managerRequests)
        }
    }

    @Test fun registerFalseAndUnregisterPreserveExactCallbackAndForwardSample() {
        val access = RecordingHeadingAndroidAccess(sensorManager).withRotationVector().apply { registerResult = false }
        val listener = RecordingHeadingListener(); val gateway = AndroidHeadingSensorGateway(access); val selection = requireNotNull(gateway.selectSensor())
        assertFalse(gateway.register(selection, listener)); val callback = requireNotNull(access.callback); val values = floatArrayOf(1f, 2f, 3f)
        callback.onSensorEvent(HeadingPlatformEvent(access.rotationToken, values, 2))
        assertEquals(1, listener.sampleCount); assertEquals(Sensor.TYPE_ROTATION_VECTOR, listener.lastSensorType)
        assertSame(values, listener.lastValues); assertEquals(2, listener.lastAccuracy); gateway.unregister(); assertSame(callback, access.unregisteredCallback)
    }

    @Test fun rotationZeroBypassesRemapAndRadiansConvertNormalizeToDegrees() {
        val access = RecordingHeadingAndroidAccess(sensorManager).apply { rotation = Surface.ROTATION_0; orientationRadians = Math.toRadians(-10.0).toFloat() }
        val heading = AndroidHeadingSensorGateway(access).headingFromRotationVector(floatArrayOf(1f))
        assertEquals(0, access.remapCallsForLastConversion); assertEquals(350f, heading, 0.0001f)
    }
}
