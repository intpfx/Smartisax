package com.smartisax.browser.platform

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.smartisax.browser.controls.QuickControlsContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class QuickControlsSettingsGatewayTest {
    private lateinit var context: Context
    private lateinit var gateway: AndroidQuickControlsSettingsGateway

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        gateway = AndroidQuickControlsSettingsGateway(context)
    }

    @Test fun brightnessAutoLocationMuteAndPowerUseExactNamespaces() {
        val resolver = context.contentResolver
        assertTrue(gateway.putBrightnessFloat(.5f))
        assertEquals(.5f, Settings.System.getFloat(resolver, QuickControlsContract.SCREEN_BRIGHTNESS_FLOAT_SETTING), 0f)

        gateway.setAutoBrightnessEnabled(true)
        assertEquals(1, Settings.System.getInt(resolver, QuickControlsContract.SCREEN_BRIGHTNESS_MODE_SETTING))
        assertEquals(1, Settings.Global.getInt(resolver, QuickControlsContract.SCREEN_BRIGHTNESS_MODE_SETTING))

        gateway.setLocationEnabled(true)
        assertEquals(3, Settings.Secure.getInt(resolver, QuickControlsContract.LOCATION_MODE_SETTING))

        gateway.setMuteEnabled(true)
        assertTrue(gateway.isMuteEnabled())
        gateway.synchronizePowerSave(false)
        assertFalse(gateway.isPowerSaveEnabled())
        assertEquals(0, Settings.Global.getInt(resolver, QuickControlsContract.FEATURE_PHONE_MODE_SETTING))
        assertEquals(0, Settings.System.getInt(resolver, QuickControlsContract.FEATURE_PHONE_MODE_SETTING))
    }

    @Test fun recorderAndWirelessStateUseFrozenSettings() {
        val resolver = context.contentResolver
        Settings.Global.putInt(resolver, QuickControlsContract.SCREEN_RECORDER_SHOW_STATUS_SETTING, 1)
        assertTrue(gateway.isRecorderTileEnabled())
        assertFalse(gateway.isRecorderActionActive())
        Settings.Global.putInt(resolver, QuickControlsContract.SCREEN_RECORDER_STATUS_SETTING, 1)
        assertTrue(gateway.isRecorderActionActive())
        Settings.Global.putInt(resolver, QuickControlsContract.SCREEN_RECORDER_EXTERNAL_SETTING, 1)
        assertTrue(gateway.isRecorderExternalMode())
        gateway.setWirelessDisplayEnabled(true)
        assertTrue(gateway.isWirelessDisplayEnabled())
    }

    @Test fun everyQuickSettingUsesItsExactNamespaceAndKeepScreenOrder() {
        val resolver = context.contentResolver

        Settings.System.putInt(resolver, QuickControlsContract.SCREEN_OFF_TIMEOUT_SETTING, 60_000)
        gateway.setKeepScreenOnEnabled(true)
        assertEquals(60_000, Settings.Secure.getInt(resolver, QuickControlsContract.SCREEN_OFF_TIMEOUT_BACKUP_SETTING))
        assertEquals(1, Settings.Global.getInt(resolver, QuickControlsContract.STAY_ON_ALLTIME_SETTING))
        Settings.System.putInt(resolver, QuickControlsContract.SCREEN_OFF_TIMEOUT_SETTING, Int.MAX_VALUE)
        gateway.setKeepScreenOnEnabled(false)
        assertEquals(0, Settings.Global.getInt(resolver, QuickControlsContract.STAY_ON_ALLTIME_SETTING))
        assertEquals(60_000, Settings.System.getInt(resolver, QuickControlsContract.SCREEN_OFF_TIMEOUT_SETTING))

        Settings.Global.putInt(resolver, QuickControlsContract.PROTECT_EYES_SETTING, 1)
        assertTrue(gateway.isProtectEyesEnabled())
        gateway.setReadingModeEnabled(true)
        assertEquals(1, Settings.Global.getInt(resolver, QuickControlsContract.READ_MODE_SETTING))
        Settings.Global.putString(resolver, QuickControlsContract.WIRELESS_CAST_NAME_SETTING, "Desk")
        assertEquals("Desk", gateway.wirelessCastName())
        gateway.clearWirelessCastName()
        assertEquals(null, Settings.Global.getString(resolver, QuickControlsContract.WIRELESS_CAST_NAME_SETTING))

        gateway.setDndEnabled(true)
        assertEquals(1, Settings.Secure.getInt(resolver, QuickControlsContract.DND_SETTING))
        gateway.setVibrateEnabled(true)
        assertEquals(1, Settings.Global.getInt(resolver, QuickControlsContract.VIBRATION_SETTING))
        gateway.setMuteEnabled(true)
        assertEquals(1, Settings.Global.getInt(resolver, QuickControlsContract.MUTE_SETTING))
        assertEquals(1, Settings.System.getInt(resolver, QuickControlsContract.MUTE_SETTING))

        gateway.setAirplaneModeEnabled(true)
        assertEquals(1, Settings.Global.getInt(resolver, QuickControlsContract.AIRPLANE_MODE_SETTING))
        Settings.Global.putInt(resolver, QuickControlsContract.MOBILE_DATA_SETTING, 1)
        assertTrue(gateway.mobileDataFallbackEnabled())
        gateway.setAutoRotateFallbackEnabled(true)
        assertEquals(1, Settings.System.getInt(resolver, QuickControlsContract.ACCELEROMETER_ROTATION_SETTING))
    }
}
