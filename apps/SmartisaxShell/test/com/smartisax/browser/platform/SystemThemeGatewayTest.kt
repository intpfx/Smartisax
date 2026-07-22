package com.smartisax.browser.platform

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.smartisax.browser.controls.ThemeController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class SystemThemeGatewayTest {
    private val application = ApplicationProvider.getApplicationContext<Context>()

    private class RecordingThemeAndroidAccess(var service: Any?, var uiMode: Int) : ThemeAndroidAccess {
        val calls = mutableListOf<String>()
        override fun uiModeService(): Any? = service.also { calls += "service" }
        override fun readNightMode(manager: UiModeManager): Int = manager.nightMode.also { calls += "nightMode" }
        override fun setNightMode(manager: UiModeManager, mode: Int) {
            calls += "set:$mode"
            manager.setNightMode(mode)
        }
        override fun configurationUiMode(): Int = uiMode.also { calls += "configuration" }
    }

    @Test fun snapshotReadsServiceNightModeThenConfigurationAndServiceIsDynamic() {
        val manager = application.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
        val access = RecordingThemeAndroidAccess(manager, Configuration.UI_MODE_NIGHT_YES)
        val gateway = AndroidSystemThemeGateway(access)
        assertEquals("dark", gateway.snapshot().mode)
        assertEquals(listOf("service", "nightMode", "configuration"), access.calls)
        access.calls.clear(); access.service = null
        assertEquals(-1, gateway.snapshot().nightMode)
        assertEquals(listOf("service", "configuration"), access.calls)
        access.calls.clear()
        assertFalse(gateway.requestNightMode(true))
        assertEquals(listOf("service"), access.calls)
    }

    @Test fun configurationNightMaskHandlesYesWithOtherBitsAndEveryLightValue() {
        val manager = application.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
        val access = RecordingThemeAndroidAccess(manager, Configuration.UI_MODE_NIGHT_UNDEFINED)
        val gateway = AndroidSystemThemeGateway(access)
        listOf(
            (Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_CAR) to "dark",
            (Configuration.UI_MODE_NIGHT_NO or Configuration.UI_MODE_TYPE_DESK) to "light",
            Configuration.UI_MODE_NIGHT_UNDEFINED to "light",
            (Configuration.UI_MODE_NIGHT_MASK or Configuration.UI_MODE_TYPE_TELEVISION) to "light",
        ).forEach { (uiMode, expectedMode) ->
            access.uiMode = uiMode; access.calls.clear()
            assertEquals(expectedMode, gateway.snapshot().mode)
            assertEquals(listOf("service", "nightMode", "configuration"), access.calls)
        }
    }

    @Test fun wrongServiceTypePreservesClassCastException() {
        val gateway = AndroidSystemThemeGateway(RecordingThemeAndroidAccess(Any(), Configuration.UI_MODE_NIGHT_NO))
        assertThrows(ClassCastException::class.java) { gateway.snapshot() }
        assertThrows(ClassCastException::class.java) { gateway.requestNightMode(true) }
        assertThrows(ClassCastException::class.java) { ThemeController(gateway).setMode("dark") }
    }

    @Test fun requestUsesExactAndroidYesAndNoConstants() {
        val manager = application.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
        val access = RecordingThemeAndroidAccess(manager, Configuration.UI_MODE_NIGHT_NO)
        val gateway = AndroidSystemThemeGateway(access)
        assertTrue(gateway.requestNightMode(true)); assertTrue(gateway.requestNightMode(false))
        assertEquals(listOf("service", "set:${UiModeManager.MODE_NIGHT_YES}", "service", "set:${UiModeManager.MODE_NIGHT_NO}"), access.calls)
    }
}
