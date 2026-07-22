package com.smartisax.browser.controls

import android.content.Context
import com.smartisax.browser.platform.AndroidSystemThemeGateway
import com.smartisax.browser.platform.SystemThemeGateway
import com.smartisax.browser.platform.ThemeSnapshot

class ThemeController internal constructor(private val gateway: SystemThemeGateway) {
    fun status(): ThemeState = gateway.snapshot().toState(ok = true, action = "")

    fun setMode(mode: String?): ThemeState = try {
        val accepted = gateway.requestNightMode(ThemeHeadingContract.requestsDark(mode))
        val snapshot = gateway.snapshot()
        if (accepted) {
            snapshot.toState(ok = true, action = ThemeHeadingContract.SET_ACTION)
        } else {
            snapshot.toState(ok = false, error = ThemeHeadingContract.UI_MODE_MANAGER_UNAVAILABLE)
        }
    } catch (error: Exception) {
        gateway.snapshot().toState(ok = false, error = error.toString())
    }

    private fun ThemeSnapshot.toState(
        ok: Boolean,
        action: String = "",
        error: String = "",
    ): ThemeState = ThemeState(ok, mode, nightMode, action, error)

    companion object {
        @JvmStatic
        fun create(context: Context): ThemeController = ThemeController(AndroidSystemThemeGateway(context))
    }
}
