package com.smartisax.browser.platform

import com.smartisax.browser.controls.ControlAction
import org.junit.Assert.assertEquals
import org.junit.Test

class RootCommandRunnerTest {
    @Test fun javaFacadeDelegatesExactScriptAndControlAction() {
        val scripts = mutableListOf<String>()
        val expected = ControlAction("root", 124, "partial\ntimeout")
        val constructor = RootCommandRunner::class.java.getDeclaredConstructor(RootCommandExecutor::class.java)
        constructor.isAccessible = true
        val runner = constructor.newInstance(RootCommandExecutor { script -> scripts += script; expected })

        assertEquals(expected, runner.execute("input keyevent 26"))
        assertEquals(listOf("input keyevent 26"), scripts)
    }
}
