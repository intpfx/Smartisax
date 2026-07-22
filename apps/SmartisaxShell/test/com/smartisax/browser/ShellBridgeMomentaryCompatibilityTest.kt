package com.smartisax.browser

import android.webkit.JavascriptInterface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

class ShellBridgeMomentaryCompatibilityTest {
    @Test
    fun keepsExactJavaOwnedMomentaryDelays() {
        assertEquals(600, privateStaticInt("SCREENSHOT_CHORD_DELAY_MS"))
        assertEquals(1500, privateStaticInt("SCREENSHOT_KEYGUARD_DELAY_MS"))
        assertEquals(120, privateStaticInt("LOCK_SCREEN_DELAY_MS"))
    }

    @Test
    fun keepsMomentaryImplementationsPrivateAndOutsideJavascriptSurface() {
        val type = ShellBridge::class.java
        listOf("scheduleScreenshotChord", "lockScreen", "goToSleepForLockScreen").forEach { name ->
            val method = type.getDeclaredMethod(name)
            assertTrue(Modifier.isPrivate(method.modifiers))
            assertFalse(method.isAnnotationPresent(JavascriptInterface::class.java))
        }

        mapOf(
            "getQuickToggleStatus" to emptyArray<Class<*>>(),
            "toggleQuickControl" to arrayOf(String::class.java),
            "setQuickBrightness" to arrayOf(String::class.java),
        ).forEach { (name, parameters) ->
            val method = type.getDeclaredMethod(name, *parameters)
            assertTrue(Modifier.isPublic(method.modifiers))
            assertFalse(Modifier.isStatic(method.modifiers))
            assertEquals(String::class.java, method.returnType)
            assertTrue(method.isAnnotationPresent(JavascriptInterface::class.java))
        }
    }

    private fun privateStaticInt(name: String): Int {
        val field = ShellBridge::class.java.getDeclaredField(name)
        assertTrue(Modifier.isPrivate(field.modifiers))
        assertTrue(Modifier.isStatic(field.modifiers))
        field.isAccessible = true
        return field.getInt(null)
    }
}
