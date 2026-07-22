package com.smartisax.browser

import android.webkit.JavascriptInterface
import com.smartisax.browser.controls.MomentaryActionGateway
import com.smartisax.browser.controls.MomentaryControlsController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

class ShellBridgeMomentaryCompatibilityTest {
    @Test fun bridgeAndQuickMethodsKeepTheirJavaVisibleShape() {
        val type = ShellBridge::class.java
        assertTrue(Modifier.isPublic(type.modifiers))
        assertTrue(Modifier.isFinal(type.modifiers))
        val annotated = type.declaredMethods.filter { it.isAnnotationPresent(JavascriptInterface::class.java) }
        assertEquals(18, annotated.size)
        assertEquals(18, annotated.map { it.name }.toSet().size)
        mapOf(
            "getQuickToggleStatus" to emptyArray<Class<*>>(),
            "toggleQuickControl" to arrayOf(String::class.java),
            "setQuickBrightness" to arrayOf(String::class.java),
        ).forEach { (name, parameters) ->
            val method = type.getDeclaredMethod(name, *parameters)
            assertEquals(String::class.java, method.returnType)
            assertTrue(Modifier.isPublic(method.modifiers))
            assertFalse(Modifier.isStatic(method.modifiers))
            assertTrue(method.isAnnotationPresent(JavascriptInterface::class.java))
        }
    }

    @Test fun controllerRemainsTheMomentaryGatewayUsedByQuickControls() {
        assertTrue(MomentaryActionGateway::class.java.isAssignableFrom(MomentaryControlsController::class.java))
    }
}
