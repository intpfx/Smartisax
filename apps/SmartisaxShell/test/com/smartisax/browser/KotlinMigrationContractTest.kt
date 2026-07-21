package com.smartisax.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KotlinMigrationContractTest {
    @Test
    fun agentProviderRetainsJavaVisibleContract() {
        val type = SmartisaxAgentProvider::class.java
        assertEquals(String::class.java, type.getMethod("id").returnType)
        assertEquals(Boolean::class.javaPrimitiveType, type.getMethod("needsVision").returnType)
        val plan = type.getMethod("plan", SmartisaxAgentRuntime.StepRequest::class.java)
        assertEquals(SmartisaxAgentAction::class.java, plan.returnType)
        assertTrue(plan.exceptionTypes.contains(Exception::class.java))
    }
}
