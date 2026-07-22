package com.smartisax.browser.platform

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import com.smartisax.browser.controls.ThemeHeadingContract

internal data class ThemeSnapshot(val mode: String, val nightMode: Int)

internal interface ThemeAndroidAccess {
    fun uiModeService(): Any?
    fun readNightMode(manager: UiModeManager): Int
    fun setNightMode(manager: UiModeManager, mode: Int)
    fun configurationUiMode(): Int
}

internal class ContextThemeAndroidAccess(context: Context) : ThemeAndroidAccess {
    private val context = context.applicationContext

    override fun uiModeService(): Any? = context.getSystemService(Context.UI_MODE_SERVICE)
    override fun readNightMode(manager: UiModeManager): Int = manager.nightMode
    override fun setNightMode(manager: UiModeManager, mode: Int) = manager.setNightMode(mode)
    override fun configurationUiMode(): Int = context.resources.configuration.uiMode
}

internal interface SystemThemeGateway {
    fun requestNightMode(dark: Boolean): Boolean
    fun snapshot(): ThemeSnapshot
}

internal class AndroidSystemThemeGateway internal constructor(
    private val access: ThemeAndroidAccess,
) : SystemThemeGateway {
    internal constructor(context: Context) : this(ContextThemeAndroidAccess(context.applicationContext))

    override fun requestNightMode(dark: Boolean): Boolean {
        val manager = access.uiModeService() as UiModeManager? ?: return false
        access.setNightMode(
            manager,
            if (dark) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO,
        )
        return true
    }

    override fun snapshot(): ThemeSnapshot {
        val manager = access.uiModeService() as UiModeManager?
        val nightMode = manager?.let(access::readNightMode) ?: -1
        val masked = access.configurationUiMode() and Configuration.UI_MODE_NIGHT_MASK
        val mode = if (masked == Configuration.UI_MODE_NIGHT_YES) {
            ThemeHeadingContract.DARK
        } else {
            ThemeHeadingContract.LIGHT
        }
        return ThemeSnapshot(mode, nightMode)
    }
}
