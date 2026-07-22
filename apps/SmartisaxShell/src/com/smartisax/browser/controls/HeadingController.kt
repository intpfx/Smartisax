package com.smartisax.browser.controls

import android.content.Context
import android.hardware.SensorManager
import com.smartisax.browser.platform.AndroidHeadingSensorGateway
import com.smartisax.browser.platform.HeadingSensorGateway
import com.smartisax.browser.platform.HeadingSensorListener

class HeadingController internal constructor(
    private val gateway: HeadingSensorGateway,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) : HeadingSensorListener {
    private val lock = Any()
    private var selectedType: Int? = null
    private var active = false
    private var source = ""
    private var accuracy = SensorManager.SENSOR_STATUS_UNRELIABLE
    private var samples = 0
    private var updatedAtMs = 0L
    private var heading: Float? = null
    private var rawHeading: Float? = null

    fun start() {
        synchronized(lock) {
            if (!gateway.hasSensorManager) {
                source = ThemeHeadingContract.SENSOR_MANAGER_UNAVAILABLE_SOURCE
                active = false
                return
            }
            if (active) return
            val selection = gateway.selectSensor()
            if (selection == null) {
                selectedType = null
                source = ThemeHeadingContract.UNAVAILABLE_SOURCE
                active = false
                return
            }
            selectedType = selection.type
            source = selection.source
            active = gateway.register(selection, this)
        }
    }

    fun stop() {
        synchronized(lock) {
            if (!gateway.hasSensorManager || !active) return
            gateway.unregister()
            active = false
        }
    }

    fun status(): HeadingState {
        return synchronized(lock) {
            val available = selectedType != null
            val error = when {
                !gateway.hasSensorManager -> ThemeHeadingContract.SENSOR_MANAGER_UNAVAILABLE_ERROR
                !available -> ThemeHeadingContract.HEADING_SENSOR_UNAVAILABLE_ERROR
                else -> ""
            }
            HeadingState(
                ok = gateway.hasSensorManager && available,
                available = available,
                active = active,
                source = source,
                accuracy = accuracy,
                samples = samples,
                updatedAtMs = updatedAtMs,
                heading = heading,
                rawHeading = rawHeading,
                error = error,
            )
        }
    }

    override fun onSensorChanged(sensorType: Int, values: FloatArray, accuracy: Int) {
        synchronized(lock) {
            if (selectedType == null || sensorType != selectedType) return
            val raw = gateway.headingFromRotationVector(values)
            if (!raw.isFinite()) return
            rawHeading = raw
            this.accuracy = accuracy
            updatedAtMs = nowMs()
            val current = heading
            heading = if (current == null || !current.isFinite() || samples == 0) {
                raw
            } else {
                ThemeHeadingContract.smoothHeading(current, raw)
            }
            samples += 1
        }
    }

    override fun onAccuracyChanged(accuracy: Int) {
        synchronized(lock) {
            this.accuracy = accuracy
        }
    }

    companion object {
        @JvmStatic
        fun create(context: Context): HeadingController = HeadingController(AndroidHeadingSensorGateway(context))
    }
}
