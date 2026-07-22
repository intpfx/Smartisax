package com.smartisax.browser.controls

import android.hardware.Sensor
import com.smartisax.browser.platform.HeadingSensorGateway
import com.smartisax.browser.platform.HeadingSensorListener
import com.smartisax.browser.platform.HeadingSensorSelection
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*
import org.junit.Test

class HeadingControllerTest {
    private class RecordingHeadingGateway(
        override var hasSensorManager: Boolean = true,
        var selection: HeadingSensorSelection? = HeadingSensorSelection(
            Sensor.TYPE_ROTATION_VECTOR, "rotation_vector", Any(),
        ),
        var registerResult: Boolean = true,
        var convertedHeading: Float = 0f,
    ) : HeadingSensorGateway {
        var registerCalls = 0
        var unregisterCalls = 0
        var conversionCalls = 0
        var registerBlock: Pair<CountDownLatch, CountDownLatch>? = null
        var unregisterBlock: Pair<CountDownLatch, CountDownLatch>? = null
        var conversionBlock: Pair<CountDownLatch, CountDownLatch>? = null
        override fun selectSensor(): HeadingSensorSelection? = selection
        override fun register(selection: HeadingSensorSelection, listener: HeadingSensorListener): Boolean {
            registerCalls += 1
            registerBlock?.let { (entered, release) -> entered.countDown(); release.await() }
            return registerResult
        }
        override fun unregister() {
            unregisterCalls += 1
            unregisterBlock?.let { (entered, release) -> entered.countDown(); release.await() }
        }
        override fun headingFromRotationVector(values: FloatArray): Float {
            conversionCalls += 1
            conversionBlock?.let { (entered, release) -> entered.countDown(); release.await() }
            return convertedHeading
        }
    }

    @Test fun registerFalseRetainsAvailableOkStateAndRetries() {
        val fake = RecordingHeadingGateway(registerResult = false)
        val controller = HeadingController(fake) { 10L }
        controller.start()
        assertEquals(HeadingState(true, true, false, "rotation_vector", 0, 0, 0, null, null), controller.status())
        controller.start(); assertEquals(2, fake.registerCalls)
    }

    @Test fun managerAndSensorAbsenceProduceExactErrors() {
        val noManager = HeadingController(RecordingHeadingGateway(false, null)) { 1L }
        noManager.start()
        assertEquals(HeadingState(false, false, false, "sensor_manager_unavailable", 0, 0, 0, null, null, "sensor_manager_unavailable"), noManager.status())
        val noSensor = HeadingController(RecordingHeadingGateway(selection = null)) { 1L }
        noSensor.start()
        assertEquals(HeadingState(false, false, false, "unavailable", 0, 0, 0, null, null, "heading_sensor_unavailable"), noSensor.status())
    }

    @Test fun activeStartIsIdempotent() {
        val fake = RecordingHeadingGateway()
        val controller = HeadingController(fake) { 1L }
        controller.start(); controller.start()
        assertEquals(1, fake.registerCalls); assertTrue(controller.status().active)
    }

    @Test fun stopRetainsStateAndUnregistersOnlyWhenActive() {
        val fake = RecordingHeadingGateway(convertedHeading = 12f)
        val controller = HeadingController(fake) { 99L }
        controller.start(); controller.onSensorChanged(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(1f), 3); controller.stop()
        assertEquals(HeadingState(true, true, false, "rotation_vector", 3, 1, 99, 12f, 12f), controller.status())
        controller.stop(); assertEquals(1, fake.unregisterCalls)
    }

    @Test fun wrongTypeAndNonFiniteSamplesUpdateNothing() {
        val fake = RecordingHeadingGateway(convertedHeading = Float.NaN)
        val controller = HeadingController(fake) { 44L }
        controller.start(); val before = controller.status()
        controller.onSensorChanged(Sensor.TYPE_GAME_ROTATION_VECTOR, floatArrayOf(1f), 3)
        assertEquals(0, fake.conversionCalls); assertEquals(before, controller.status())
        controller.onSensorChanged(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(1f), 3)
        assertEquals(1, fake.conversionCalls); assertEquals(before, controller.status())
    }

    @Test fun firstFiniteSampleDirectlySetsAllAcceptedMetadata() {
        val fake = RecordingHeadingGateway(convertedHeading = 271.25f)
        val controller = HeadingController(fake) { 77L }
        controller.start(); controller.onSensorChanged(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(9f), 2)
        assertEquals(HeadingState(true, true, true, "rotation_vector", 2, 1, 77, 271.25f, 271.25f), controller.status())
    }

    @Test fun belowThresholdStillUpdatesMetadataAndCountWithoutMovingHeading() {
        val fake = RecordingHeadingGateway(convertedHeading = 100f); var now = 10L
        val controller = HeadingController(fake) { now }
        controller.start(); controller.onSensorChanged(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(1f), 2)
        fake.convertedHeading = 100.699f; now = 11L
        controller.onSensorChanged(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(2f), 3)
        val state = controller.status()
        assertEquals(100f, state.heading!!, 0.0001f); assertEquals(100.699f, state.rawHeading!!, 0.0001f)
        assertEquals(3, state.accuracy); assertEquals(2, state.samples); assertEquals(11L, state.updatedAtMs)
    }

    private fun headingAfter(initial: Float, next: Float): HeadingState {
        val fake = RecordingHeadingGateway(convertedHeading = initial); var now = 1L
        val controller = HeadingController(fake) { now }
        controller.start(); controller.onSensorChanged(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(1f), 1)
        fake.convertedHeading = next; now = 2L
        controller.onSensorChanged(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(2f), 2)
        return controller.status()
    }

    @Test fun exactPointSevenUsesNormalSmoothing() = assertEquals(100f + 0.7f * 0.18f, headingAfter(100f, 100.7f).heading!!, 0.0001f)
    @Test fun exactFortyFiveUsesNormalAndAboveFortyFiveUsesLargeSmoothing() {
        assertEquals(100f + 45f * 0.18f, headingAfter(100f, 145f).heading!!, 0.0001f)
        assertEquals(100f + 45.001f * 0.34f, headingAfter(100f, 145.001f).heading!!, 0.0001f)
    }
    @Test fun wrapAndNegativeOneEightyTieTakePositiveShortestPath() {
        assertEquals(353.6f, headingAfter(350f, 10f).heading!!, 0.0001f)
        assertEquals(61.2f, headingAfter(0f, 180f).heading!!, 0.0001f)
    }

    @Test fun accuracyCallbackChangesOnlyAccuracyWithoutSensorFilter() {
        val fake = RecordingHeadingGateway(convertedHeading = 20f); var now = 5L
        val controller = HeadingController(fake) { now }
        controller.start(); controller.onSensorChanged(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(1f), 1)
        val before = controller.status(); now = 99L; controller.onAccuracyChanged(3)
        assertEquals(before.copy(accuracy = 3), controller.status())
    }

    private fun awaitBlockedOnControllerLock(thread: Thread) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (thread.isAlive && thread.state != Thread.State.BLOCKED && System.nanoTime() < deadline) Thread.sleep(1)
        assertTrue("status thread never attempted the occupied controller monitor", thread.isAlive)
        assertEquals(Thread.State.BLOCKED, thread.state)
    }
    private fun joinCompleted(thread: Thread) {
        thread.join(TimeUnit.SECONDS.toMillis(5)); assertFalse("thread did not complete: ${thread.name}", thread.isAlive)
    }

    private fun assertStatusBlocksWhile(
        configure: (RecordingHeadingGateway, CountDownLatch, CountDownLatch) -> Unit,
        operation: (HeadingController) -> Unit,
        assertState: (HeadingState) -> Unit,
        startFirst: Boolean = false,
    ) {
        val entered = CountDownLatch(1); val release = CountDownLatch(1); val fake = RecordingHeadingGateway()
        val controller = HeadingController(fake) { 8L }
        if (startFirst) controller.start()
        configure(fake, entered, release)
        val snapshot = AtomicReference<HeadingState?>(); val statusStarted = CountDownLatch(1)
        val worker = Thread({ operation(controller) }, "heading-worker")
        val status = Thread({ statusStarted.countDown(); snapshot.set(controller.status()) }, "heading-status")
        try {
            worker.start(); assertTrue(entered.await(5, TimeUnit.SECONDS)); status.start(); assertTrue(statusStarted.await(5, TimeUnit.SECONDS))
            awaitBlockedOnControllerLock(status); release.countDown(); joinCompleted(worker); joinCompleted(status); assertState(requireNotNull(snapshot.get()))
        } finally {
            release.countDown(); worker.interrupt(); status.interrupt(); worker.join(5000); status.join(5000)
        }
    }

    @Test fun statusSharesTheStartLock() = assertStatusBlocksWhile(
        { fake, entered, release -> fake.registerBlock = entered to release },
        { it.start() }, { assertTrue(it.active) },
    )
    @Test fun statusSharesTheStopLock() = assertStatusBlocksWhile(
        { fake, entered, release -> fake.unregisterBlock = entered to release },
        { it.stop() }, { assertFalse(it.active) }, startFirst = true,
    )
    @Test fun statusSharesTheSampleConversionLock() = assertStatusBlocksWhile(
        { fake, entered, release -> fake.convertedHeading = 42f; fake.conversionBlock = entered to release },
        { it.onSensorChanged(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(1f), 2) },
        { assertEquals(42f, it.heading!!, 0f) }, startFirst = true,
    )
}
