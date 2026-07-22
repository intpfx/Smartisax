package com.smartisax.browser

import android.webkit.JavascriptInterface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

class ShellBridgeCompatibilityTest {
    @Test
    fun themeHeadingInteropAndLifecycleWrappersStayExact() {
        val type = ShellBridge::class.java
        mapOf(
            "getSystemThemeStatus" to emptyArray<Class<*>>(),
            "getHeadingStatus" to emptyArray<Class<*>>(),
            "setSystemThemeMode" to arrayOf(String::class.java),
        ).forEach { (name, parameters) ->
            val method = type.getDeclaredMethod(name, *parameters)
            assertTrue(method.isAnnotationPresent(JavascriptInterface::class.java))
            assertEquals(String::class.java, method.returnType)
            assertTrue(Modifier.isPublic(method.modifiers))
            assertFalse(Modifier.isStatic(method.modifiers))
        }
        listOf("startHeadingProvider", "stopHeadingProvider").forEach { name ->
            val method = type.getDeclaredMethod(name)
            assertFalse(method.isAnnotationPresent(JavascriptInterface::class.java))
            assertEquals(Void.TYPE, method.returnType)
            assertTrue(Modifier.isPublic(method.modifiers))
            assertFalse(Modifier.isStatic(method.modifiers))
        }
    }

    @Test
    fun bridgeKeepsExactJavascriptContract() {
        val expected: Map<String, Array<Class<*>>> = mapOf(
            "getWirelessAdbStatus" to emptyArray<Class<*>>(),
            "enableWirelessAdb" to emptyArray<Class<*>>(),
            "disableWirelessAdb" to emptyArray<Class<*>>(),
            "getPortalStatus" to emptyArray<Class<*>>(),
            "enablePortal" to emptyArray<Class<*>>(),
            "disablePortal" to emptyArray<Class<*>>(),
            "enablePortalAutoStart" to emptyArray<Class<*>>(),
            "disablePortalAutoStart" to emptyArray<Class<*>>(),
            "getAgentStatus" to emptyArray<Class<*>>(),
            "saveAgentConfig" to arrayOf(String::class.java),
            "startAgent" to arrayOf(String::class.java),
            "stopAgent" to emptyArray<Class<*>>(),
            "getSystemThemeStatus" to emptyArray<Class<*>>(),
            "getHeadingStatus" to emptyArray<Class<*>>(),
            "setSystemThemeMode" to arrayOf(String::class.java),
            "getQuickToggleStatus" to emptyArray<Class<*>>(),
            "toggleQuickControl" to arrayOf(String::class.java),
            "setQuickBrightness" to arrayOf(String::class.java),
        )
        val type = ShellBridge::class.java
        assertTrue(Modifier.isPublic(type.modifiers))
        assertTrue(Modifier.isFinal(type.modifiers))
        val annotated = type.declaredMethods
            .filter { it.isAnnotationPresent(JavascriptInterface::class.java) }
        assertEquals(18, annotated.size)
        assertEquals(18, annotated.map { it.name }.toSet().size)
        val actual = annotated.associateBy { it.name }
        assertEquals(expected.keys, actual.keys)
        expected.forEach { (name, parameters) ->
            val method = type.getDeclaredMethod(name, *parameters)
            assertEquals(String::class.java, method.returnType)
            assertTrue(Modifier.isPublic(method.modifiers))
            assertFalse(Modifier.isStatic(method.modifiers))
        }
        listOf("startHeadingProvider", "stopHeadingProvider").forEach { name ->
            val lifecycle = type.getDeclaredMethod(name)
            assertEquals(Void.TYPE, lifecycle.returnType)
            assertTrue(Modifier.isPublic(lifecycle.modifiers))
            assertFalse(Modifier.isStatic(lifecycle.modifiers))
        }
    }
}
