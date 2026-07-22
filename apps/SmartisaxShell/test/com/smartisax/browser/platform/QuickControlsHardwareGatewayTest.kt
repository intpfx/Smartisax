package com.smartisax.browser.platform

import android.content.Context
import android.net.wifi.WifiManager
import androidx.test.core.app.ApplicationProvider
import com.smartisax.browser.controls.QuickControlsContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.lang.reflect.Modifier

@RunWith(RobolectricTestRunner::class)
class QuickControlsHardwareGatewayTest {
    @Test fun realGatewayReadsAndWritesWifiThroughLegacyHiddenMethod() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val shadow = shadowOf(manager)
        val gateway = AndroidQuickControlsHardwareGateway(context)
        shadow.setWifiState(WifiManager.WIFI_STATE_ENABLED)
        assertEquals(true, gateway.wifiStateEnabled())

        gateway.setWifiEnabled(false)

        assertEquals(WifiManager.WIFI_STATE_DISABLED, manager.wifiState)
        assertEquals(false, gateway.wifiStateEnabled())
    }

    @Test fun wifiLabelKeepsLegacyQuoteAndUnknownFiltering() {
        assertEquals("Office", AndroidQuickControlsHardwareGateway.cleanWifiLabel("\"Office\""))
        assertEquals(" Office ", AndroidQuickControlsHardwareGateway.cleanWifiLabel(" Office "))
        assertEquals("", AndroidQuickControlsHardwareGateway.cleanWifiLabel("<unknown ssid>"))
        assertEquals("", AndroidQuickControlsHardwareGateway.cleanWifiLabel(null))
    }

    @Test fun exactHiddenMethodAndServiceNamesComeOnlyFromContract() {
        assertEquals("getWifiState", QuickControlsContract.GET_WIFI_STATE_METHOD)
        assertEquals("setWifiEnabled", QuickControlsContract.SET_WIFI_ENABLED_METHOD)
        assertEquals("isDataEnabled", QuickControlsContract.IS_DATA_ENABLED_METHOD)
        assertEquals("setDataEnabled", QuickControlsContract.SET_DATA_ENABLED_METHOD)
        assertEquals("setTemporaryBrightness", QuickControlsContract.SET_TEMPORARY_BRIGHTNESS_METHOD)
        assertEquals("disconnectWifiDisplay", QuickControlsContract.DISCONNECT_WIFI_DISPLAY_METHOD)
        assertEquals("setPowerSaveModeEnabled", QuickControlsContract.SET_POWER_SAVE_ENABLED_METHOD)
        assertEquals("setAirplaneMode", QuickControlsContract.SET_AIRPLANE_MODE_METHOD)
        assertEquals("display", QuickControlsContract.DISPLAY_SERVICE)
        assertNull(AndroidQuickControlsHardwareGateway.acceptedBluetoothResult(null))
        assertEquals(false, AndroidQuickControlsHardwareGateway.acceptedBluetoothResult(false))
    }

    @Test fun torchCameraIdRetainsCrossThreadVisibility() {
        val field = AndroidQuickControlsHardwareGateway::class.java.getDeclaredField("torchCameraId")
        assertTrue(Modifier.isVolatile(field.modifiers))
    }
}
