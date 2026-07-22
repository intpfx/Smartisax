package com.smartisax.browser.platform

import com.smartisax.browser.controls.QuickControlsContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickControlsHardwareGatewayTest {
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
}
