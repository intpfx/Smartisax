package com.smartisax.browser.platform

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.telephony.TelephonyManager
import com.smartisax.browser.controls.BrightnessHardwareGateway
import com.smartisax.browser.controls.QuickControlsContract
import com.smartisax.browser.controls.legacyTrim
import java.lang.reflect.Method

internal data class TorchPlatformState(val enabled: Boolean, val available: Boolean)

internal interface QuickControlsHardwareGateway : BrightnessHardwareGateway {
    fun wifiStateEnabled(): Boolean
    fun wifiLabel(): String
    fun setWifiEnabled(enabled: Boolean)
    @Throws(Exception::class) fun mobileDataNativeEnabled(): Boolean
    fun setMobileDataEnabled(enabled: Boolean)
    fun bluetoothEnabled(): Boolean
    fun setBluetoothEnabled(enabled: Boolean): Boolean?
    fun hotspotEnabled(): Boolean
    fun setHotspotEnabled(enabled: Boolean)
    @Throws(Exception::class) fun autoRotateNativeEnabled(): Boolean
    @Throws(Exception::class) fun setAutoRotateNativeEnabled(enabled: Boolean)
    fun disconnectWirelessDisplay()
    fun setPowerSaveEnabled(enabled: Boolean)
    fun torchState(): TorchPlatformState
    fun setTorchEnabled(enabled: Boolean)
    fun setAirplaneModeEnabled(enabled: Boolean)
    fun userActivity()
}

@Suppress("DEPRECATION")
internal class AndroidQuickControlsHardwareGateway(context: Context) : QuickControlsHardwareGateway {
    private val context = context.applicationContext
    private val torchLock = Any()
    private var torchCallbackRegistered = false
    private var torchAvailable = false
    @Volatile private var torchEnabled = false
    @Volatile private var torchCameraId = ""
    private val handler = Handler(Looper.getMainLooper())
    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId != torchCameraId) return
            synchronized(torchLock) {
                torchAvailable = false
                torchEnabled = false
            }
        }

        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId != torchCameraId) return
            torchEnabled = enabled
            synchronized(torchLock) {
                torchAvailable = true
            }
        }
    }

    override fun wifiStateEnabled(): Boolean = wifiManager()?.wifiState == WifiManager.WIFI_STATE_ENABLED

    override fun wifiLabel(): String = try {
        cleanWifiLabel(wifiManager()?.connectionInfo?.ssid)
    } catch (_: Exception) {
        ""
    }

    override fun setWifiEnabled(enabled: Boolean) {
        val manager = wifiManager() ?: error("wifi_manager_unavailable")
        invokeBoolean(manager, QuickControlsContract.SET_WIFI_ENABLED_METHOD, enabled)
    }

    override fun mobileDataNativeEnabled(): Boolean {
        val manager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: error("telephony_manager_unavailable")
        return invokeNoArg(manager, QuickControlsContract.IS_DATA_ENABLED_METHOD) == true
    }

    override fun setMobileDataEnabled(enabled: Boolean) {
        val manager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: error("telephony_manager_unavailable")
        invokeBoolean(manager, QuickControlsContract.SET_DATA_ENABLED_METHOD, enabled)
    }

    override fun bluetoothEnabled(): Boolean = BluetoothAdapter.getDefaultAdapter()?.isEnabled == true

    @SuppressLint("MissingPermission")
    override fun setBluetoothEnabled(enabled: Boolean): Boolean? {
        val adapter = BluetoothAdapter.getDefaultAdapter() ?: return null
        return acceptedBluetoothResult(if (enabled) adapter.enable() else adapter.disable())
    }

    override fun hotspotEnabled(): Boolean = try {
        val manager = wifiManager() ?: return false
        invokeNoArg(manager, QuickControlsContract.GET_WIFI_AP_STATE_METHOD) ==
            QuickControlsContract.HOTSPOT_ENABLED_STATE
    } catch (_: Exception) {
        false
    }

    override fun setHotspotEnabled(enabled: Boolean) {
        val manager = wifiManager() ?: error("wifi_manager_unavailable")
        if (enabled) {
            val callbackClass = Class.forName(QuickControlsContract.HOTSPOT_CALLBACK_CLASS)
            method(manager.javaClass, QuickControlsContract.START_TETHERED_HOTSPOT_METHOD, callbackClass)
                .invoke(manager, null)
        } else {
            invokeNoArg(manager, QuickControlsContract.STOP_SOFT_AP_METHOD)
        }
    }

    override fun autoRotateNativeEnabled(): Boolean {
        val policy = Class.forName(QuickControlsContract.ROTATION_POLICY_CLASS)
        val locked = method(policy, QuickControlsContract.IS_ROTATION_LOCKED_METHOD, Context::class.java)
            .invoke(null, context)
        return locked != true
    }

    override fun setAutoRotateNativeEnabled(enabled: Boolean) {
        val policy = Class.forName(QuickControlsContract.ROTATION_POLICY_CLASS)
        method(policy, QuickControlsContract.SET_ROTATION_LOCK_METHOD, Context::class.java, Boolean::class.javaPrimitiveType!!)
            .invoke(null, context, !enabled)
    }

    override fun setTemporaryBrightness(value: Float) {
        val displayManager = context.getSystemService(QuickControlsContract.DISPLAY_SERVICE) ?: return
        method(displayManager.javaClass, QuickControlsContract.SET_TEMPORARY_BRIGHTNESS_METHOD, Float::class.javaPrimitiveType!!)
            .invoke(displayManager, value)
    }

    override fun disconnectWirelessDisplay() {
        val displayManager = context.getSystemService(QuickControlsContract.DISPLAY_SERVICE) ?: return
        invokeNoArg(displayManager, QuickControlsContract.DISCONNECT_WIFI_DISPLAY_METHOD)
    }

    override fun setPowerSaveEnabled(enabled: Boolean) {
        val manager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: error("power_manager_unavailable")
        method(manager.javaClass, QuickControlsContract.SET_POWER_SAVE_ENABLED_METHOD, Boolean::class.javaPrimitiveType!!)
            .invoke(manager, enabled)
    }

    override fun torchState(): TorchPlatformState {
        ensureTorchCallback()
        return synchronized(torchLock) { TorchPlatformState(torchEnabled, torchAvailable) }
    }

    override fun setTorchEnabled(enabled: Boolean) {
        ensureTorchCallback()
        val cameraId = synchronized(torchLock) { torchCameraId }
        if (cameraId.isEmpty()) error("torch_camera_unavailable")
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: error("camera_manager_unavailable")
        manager.setTorchMode(cameraId, enabled)
    }

    override fun setAirplaneModeEnabled(enabled: Boolean) {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: error("connectivity_manager_unavailable")
        invokeBoolean(manager, QuickControlsContract.SET_AIRPLANE_MODE_METHOD, enabled)
    }

    override fun userActivity() {
        val manager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        method(
            manager.javaClass,
            QuickControlsContract.USER_ACTIVITY_METHOD,
            Long::class.javaPrimitiveType!!,
            Boolean::class.javaPrimitiveType!!,
        ).invoke(manager, SystemClock.uptimeMillis(), false)
    }

    private fun ensureTorchCallback() {
        synchronized(torchLock) {
            if (torchCallbackRegistered) return
            torchCallbackRegistered = true
        }
        try {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            if (manager == null) {
                synchronized(torchLock) { torchAvailable = false }
                return
            }
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                val characteristics = manager.getCameraCharacteristics(id)
                characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    characteristics.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            }
            synchronized(torchLock) {
                torchCameraId = cameraId.orEmpty()
                torchAvailable = torchCameraId.isNotEmpty()
                torchEnabled = false
            }
            if (cameraId != null) manager.registerTorchCallback(torchCallback, handler)
        } catch (_: Exception) {
            synchronized(torchLock) {
                torchAvailable = false
                torchEnabled = false
            }
        }
    }

    private fun wifiManager(): WifiManager? = context.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    companion object {
        internal fun cleanWifiLabel(value: String?): String {
            val cleaned = legacyTrim(value.orEmpty().replace("\"", ""))
            return if (cleaned == "<unknown ssid>") "" else cleaned
        }

        internal fun acceptedBluetoothResult(value: Boolean?): Boolean? = value

        private fun invokeNoArg(target: Any, name: String): Any? = method(target.javaClass, name).invoke(target)
        private fun invokeBoolean(target: Any, name: String, value: Boolean) {
            method(target.javaClass, name, Boolean::class.javaPrimitiveType!!).invoke(target, value)
        }
        private fun method(target: Class<*>, name: String, vararg parameters: Class<*>): Method {
            val result = try {
                target.getMethod(name, *parameters)
            } catch (_: NoSuchMethodException) {
                target.getDeclaredMethod(name, *parameters)
            }
            result.isAccessible = true
            return result
        }
    }
}
