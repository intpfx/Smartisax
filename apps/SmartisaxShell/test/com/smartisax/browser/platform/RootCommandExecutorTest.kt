package com.smartisax.browser.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RootCommandExecutorTest {
    @Test
    fun successAndFailureKeepExactExitAndOutput() {
        val executor = KpRootCommandExecutor(executable = "/bin/sh")

        val success = executor.execute("printf 'first\\nsecond\\n'")
        assertEquals("root", success.backend)
        assertEquals(0, success.exitCode)
        assertEquals("first\nsecond\n", success.output)

        val failure = executor.execute("printf 'failed\\n'; exit 7")
        assertEquals("root", failure.backend)
        assertEquals(7, failure.exitCode)
        assertEquals("failed\n", failure.output)
    }

    @Test
    fun timeoutAndLaunchExceptionKeepLegacySemantics() {
        val timeout = KpRootCommandExecutor(executable = "/bin/sh", timeoutSeconds = 0)
            .execute("printf pending; sleep 0.1")
        assertEquals("root", timeout.backend)
        assertEquals(124, timeout.exitCode)
        assertEquals("pending\ntimeout", timeout.output)

        val missing = KpRootCommandExecutor(executable = "/definitely/missing/kp")
            .execute("echo unreachable")
        assertEquals("root", missing.backend)
        assertEquals(125, missing.exitCode)
        assertTrue(missing.output.startsWith("java.io.IOException:"))
        assertTrue(missing.output.contains("/definitely/missing/kp"))
    }
}
