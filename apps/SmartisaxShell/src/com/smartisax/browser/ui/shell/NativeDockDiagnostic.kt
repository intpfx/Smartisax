package com.smartisax.browser.ui.shell

import android.content.Intent
import android.content.pm.ApplicationInfo

internal object NativeDockDiagnostic {
    const val EXTRA_ENABLED = "com.smartisax.browser.extra.NATIVE_DOCK_DIAGNOSTIC"

    fun isEnabled(applicationInfo: ApplicationInfo, intent: Intent?): Boolean =
        applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0 &&
            intent?.getBooleanExtra(EXTRA_ENABLED, false) == true

    fun modeChanged(currentlyEnabled: Boolean, applicationInfo: ApplicationInfo, intent: Intent?): Boolean =
        currentlyEnabled != isEnabled(applicationInfo, intent)
}
