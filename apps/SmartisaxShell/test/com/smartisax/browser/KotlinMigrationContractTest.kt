package com.smartisax.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

class KotlinMigrationContractTest {
    @Test
    fun agentProviderRetainsJavaVisibleContract() {
        val type = Class.forName("com.smartisax.browser.SmartisaxAgentProvider")
        assertFalse(Modifier.isPublic(type.modifiers))
        assertTrue(type.isInterface)
        assertTrue(Modifier.isAbstract(type.modifiers))
        assertEquals(String::class.java, type.getMethod("id").returnType)
        assertEquals(Boolean::class.javaPrimitiveType, type.getMethod("needsVision").returnType)
        val plan = type.getMethod("plan", SmartisaxAgentRuntime.StepRequest::class.java)
        assertEquals(SmartisaxAgentAction::class.java, plan.returnType)
        assertTrue(plan.exceptionTypes.contains(Exception::class.java))
    }
}
