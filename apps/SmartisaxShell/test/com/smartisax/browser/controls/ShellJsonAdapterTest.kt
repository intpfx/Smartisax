package com.smartisax.browser.controls

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ShellJsonAdapterTest {
    private val quickKeys = listOf(
        "wifi", "mobileData", "bluetooth", "location", "autoBrightness",
        "keepScreenOn", "protectEyes", "readingMode", "hotspot", "wirelessTnt",
        "autoRotate", "dnd", "powerSave", "vibrate", "mute", "flashlight",
        "airplane", "recordScreen", "screenshot", "lockScreen",
    )

@Test
fun legacyJsonFieldsNullsOrderAndClampsStayExact() {
    val toggles = quickKeys.map { key ->
        QuickToggleState(
            key = key,
            enabled = false,
            available = key != "flashlight",
            momentary = key == "screenshot" || key == "lockScreen",
            error = if (key == "flashlight") "camera_unavailable" else "",
        )
    }
    val quick = org.json.JSONObject(
        ShellJsonAdapter.quickControls(
            QuickControlsState(
                brightness = BrightnessState(128, automatic = true),
                toggles = toggles,
            ),
        ),
    )
    assertTrue(quick.getBoolean("ok"))
    assertEquals("", quick.getString("actionKey"))
    assertTrue(quick.isNull("actionExit"))
    assertEquals("native-settings", quick.getString("backend"))
    assertEquals("", quick.getString("action"))
    assertEquals(128, quick.getJSONObject("brightness").getInt("level"))
    assertEquals(1, quick.getJSONObject("brightness").getInt("min"))
    assertEquals(255, quick.getJSONObject("brightness").getInt("max"))
    assertTrue(quick.getJSONObject("brightness").getBoolean("auto"))
    val actualKeys = (0 until quick.getJSONArray("toggles").length()).map { index ->
        quick.getJSONArray("toggles").getJSONObject(index).getString("key")
    }
    assertEquals(quickKeys, actualKeys)
    toggles.forEachIndexed { index, expected ->
        val actual = quick.getJSONArray("toggles").getJSONObject(index)
        assertEquals(expected.key, actual.getString("key"))
        assertEquals(expected.enabled, actual.getBoolean("enabled"))
        assertEquals(expected.available, actual.getBoolean("available"))
        assertEquals(expected.momentary, actual.getBoolean("momentary"))
        assertEquals(expected.detail, actual.getString("detail"))
        assertEquals(expected.error, actual.getString("error"))
    }
    assertTrue(quick.getJSONArray("toggles").getJSONObject(18).getBoolean("momentary"))
    assertTrue(quick.getJSONArray("toggles").getJSONObject(19).getBoolean("momentary"))
    val flashlight = quick.getJSONArray("toggles").getJSONObject(15)
    assertEquals("flashlight", flashlight.getString("key"))
    assertFalse(flashlight.getBoolean("enabled"))
    assertFalse(flashlight.getBoolean("available"))
    assertFalse(flashlight.getBoolean("momentary"))
    assertEquals("", flashlight.getString("detail"))
    assertEquals("camera_unavailable", flashlight.getString("error"))

    val wirelessState = WirelessAdbState(
        ok = true,
        backend = "binder",
        enabled = true,
        ip = "192.0.2.10",
        bssid = "aa:bb:cc:dd:ee:ff",
        port = 37099,
        rawPort = "raw",
        statusExit = 0,
        log = " x".repeat(1_300),
    )
    val wireless = org.json.JSONObject(ShellJsonAdapter.wirelessAdb(wirelessState))
    assertTrue(wireless.getBoolean("ok"))
    assertEquals("binder", wireless.getString("backend"))
    assertTrue(wireless.getBoolean("enabled"))
    assertTrue(wireless.getBoolean("active"))
    assertEquals("192.0.2.10", wireless.getString("ip"))
    assertEquals("aa:bb:cc:dd:ee:ff", wireless.getString("bssid"))
    assertEquals(37099, wireless.getInt("port"))
    assertEquals("192.0.2.10:37099", wireless.getString("connect"))
    assertEquals("raw", wireless.getString("rawPort"))
    assertEquals(0, wireless.getInt("statusExit"))
    assertTrue(wireless.isNull("actionExit"))
    assertEquals("", wireless.getString("actionBackend"))
    assertEquals("", wireless.getString("action"))
    assertEquals(1_200, wireless.getString("log").length)
    val wirelessAction = JSONObject(
        ShellJsonAdapter.wirelessAdb(
            wirelessState.copy(action = ControlAction("root", 7, " applied ")),
        ),
    )
    assertEquals(7, wirelessAction.getInt("actionExit"))
    assertEquals("root", wirelessAction.getString("actionBackend"))
    assertEquals("applied", wirelessAction.getString("action"))
    val inactiveWireless = JSONObject(
        ShellJsonAdapter.wirelessAdb(wirelessState.copy(enabled = false)),
    )
    assertFalse(inactiveWireless.getBoolean("active"))
    assertEquals("", inactiveWireless.getString("connect"))

    val heading = org.json.JSONObject(
        ShellJsonAdapter.heading(
            HeadingState(true, true, true, "rotation_vector", 3, 1, 10L, Float.NaN, null),
        ),
    )
    assertTrue(heading.getBoolean("ok"))
    assertTrue(heading.getBoolean("available"))
    assertTrue(heading.getBoolean("active"))
    assertEquals("rotation_vector", heading.getString("source"))
    assertEquals(3, heading.getInt("accuracy"))
    assertEquals(1, heading.getInt("samples"))
    assertEquals(10L, heading.getLong("updatedAtMs"))
    assertTrue(heading.isNull("heading"))
    assertTrue(heading.isNull("rawHeading"))
    assertFalse(heading.has("error"))
    val headingError = JSONObject(
        ShellJsonAdapter.heading(
            HeadingState(false, false, false, "unavailable", 0, 0, 0L, null, null, "missing"),
        ),
    )
    assertEquals("missing", headingError.getString("error"))

    val actionQuick = org.json.JSONObject(
        ShellJsonAdapter.quickControls(
            QuickControlsState(
                brightness = BrightnessState(10, automatic = false),
                toggles = toggles,
                actionKey = "wifi",
                action = ControlAction("root", 2, " failed "),
            ),
        ),
    )
    assertFalse(actionQuick.getBoolean("ok"))
    assertEquals("wifi", actionQuick.getString("actionKey"))
    assertEquals("root", actionQuick.getString("backend"))
    assertEquals(2, actionQuick.getInt("actionExit"))
    assertEquals("failed", actionQuick.getString("action"))

    val themeOk = org.json.JSONObject(
        ShellJsonAdapter.theme(ThemeState(true, "dark", 2, action = "set_system_theme")),
    )
    assertEquals("ui_mode_manager", themeOk.getString("backend"))
    assertTrue(themeOk.getBoolean("ok"))
    assertEquals("dark", themeOk.getString("mode"))
    assertEquals(2, themeOk.getInt("nightMode"))
    assertEquals("set_system_theme", themeOk.getString("action"))
    assertFalse(themeOk.has("error"))
    val themeError = org.json.JSONObject(
        ShellJsonAdapter.theme(ThemeState(false, "light", -1, error = "missing")),
    )
    assertEquals("missing", themeError.getString("error"))
    assertFalse(themeError.getBoolean("ok"))
    assertEquals("light", themeError.getString("mode"))
    assertEquals(-1, themeError.getInt("nightMode"))
    assertFalse(themeError.has("action"))

    assertEquals("", ShellJsonAdapter.trimForUi(null))
    assertEquals("trimmed", ShellJsonAdapter.trimForUi("  trimmed  "))
    assertEquals(1_200, ShellJsonAdapter.trimForUi("x".repeat(1_201)).length)
}

@Test
fun headingUsesLegacyPrimitiveDoubleSerialization() {
    val finiteState = HeadingState(
        true,
        true,
        true,
        "rotation_vector",
        3,
        2,
        11L,
        12.34f,
        56.78f,
    )
    val finiteExpected = JSONObject()
        .put("ok", true)
        .put("available", true)
        .put("active", true)
        .put("source", "rotation_vector")
        .put("accuracy", 3)
        .put("samples", 2)
        .put("updatedAtMs", 11L)
        .put("heading", 12.34f.toDouble())
        .put("rawHeading", 56.78f.toDouble())
        .toString()
    assertEquals(finiteExpected, ShellJsonAdapter.heading(finiteState))

    val negativeZeroState = finiteState.copy(heading = -0.0f, rawHeading = -0.0f)
    val negativeZeroExpected = JSONObject()
        .put("ok", true)
        .put("available", true)
        .put("active", true)
        .put("source", "rotation_vector")
        .put("accuracy", 3)
        .put("samples", 2)
        .put("updatedAtMs", 11L)
        .put("heading", (-0.0f).toDouble())
        .put("rawHeading", (-0.0f).toDouble())
        .toString()
    assertEquals(negativeZeroExpected, ShellJsonAdapter.heading(negativeZeroState))

    listOf(Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NaN, null).forEach { value ->
        val nonFinite = JSONObject(
            ShellJsonAdapter.heading(finiteState.copy(heading = value, rawHeading = value)),
        )
        assertTrue(nonFinite.isNull("heading"))
        assertTrue(nonFinite.isNull("rawHeading"))
    }
}

@Test
fun themeAndUnavailableHeadingCompleteStringsStayExact() {
    assertEquals(
        "{\"ok\":true,\"backend\":\"ui_mode_manager\",\"mode\":\"dark\",\"nightMode\":2,\"action\":\"\"}",
        ShellJsonAdapter.theme(ThemeState(true, "dark", 2)),
    )
    assertEquals(
        "{\"ok\":false,\"backend\":\"ui_mode_manager\",\"mode\":\"light\",\"nightMode\":-1,\"error\":\"ui_mode_manager_unavailable\"}",
        ShellJsonAdapter.theme(
            ThemeState(false, "light", -1, error = "ui_mode_manager_unavailable"),
        ),
    )
    assertEquals(
        "{\"ok\":false,\"available\":false,\"active\":false,\"source\":\"unavailable\",\"accuracy\":0,\"samples\":0,\"updatedAtMs\":0,\"heading\":null,\"rawHeading\":null,\"error\":\"heading_sensor_unavailable\"}",
        ShellJsonAdapter.heading(
            HeadingState(
                false,
                false,
                false,
                "unavailable",
                0,
                0,
                0,
                null,
                null,
                "heading_sensor_unavailable",
            ),
        ),
    )
}

@Test
fun trimForUiUsesLegacyJavaBoundaryAndClampSemantics() {
    assertEquals("legacy", ShellJsonAdapter.trimForUi("\u0000\t legacy \r\u001f"))
    assertEquals("\u00a0retained\u00a0", ShellJsonAdapter.trimForUi("\u00a0retained\u00a0"))
    val overLimit = "\u0020" + "x".repeat(1_199) + "yz"
    assertEquals("x".repeat(1_199) + "y", ShellJsonAdapter.trimForUi(overLimit))
}
}
