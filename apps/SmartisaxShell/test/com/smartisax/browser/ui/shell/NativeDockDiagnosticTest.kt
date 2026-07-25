package com.smartisax.browser.ui.shell

import android.content.Intent
import android.content.pm.ApplicationInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NativeDockDiagnosticTest {
    @Test
    fun nativeDockPreviewRequiresBothDebugBuildAndExplicitIntentFlag() {
        val previewIntent = Intent().putExtra(NativeDockDiagnostic.EXTRA_ENABLED, true)
        val debugInfo = ApplicationInfo().apply {
            flags = ApplicationInfo.FLAG_DEBUGGABLE
        }

        assertTrue(NativeDockDiagnostic.isEnabled(debugInfo, previewIntent))
        assertFalse(NativeDockDiagnostic.isEnabled(ApplicationInfo(), previewIntent))
        assertFalse(NativeDockDiagnostic.isEnabled(debugInfo, Intent()))
    }

    @Test
    fun diagnosticModeChangeIsDetectedForSingleTaskRecreation() {
        val debugInfo = ApplicationInfo().apply {
            flags = ApplicationInfo.FLAG_DEBUGGABLE
        }
        val enabled = Intent().putExtra(NativeDockDiagnostic.EXTRA_ENABLED, true)

        assertTrue(NativeDockDiagnostic.modeChanged(false, debugInfo, enabled))
        assertTrue(NativeDockDiagnostic.modeChanged(true, debugInfo, Intent()))
        assertFalse(NativeDockDiagnostic.modeChanged(true, debugInfo, enabled))
    }
}
