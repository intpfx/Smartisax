package com.smartisax.browser.controls

import android.content.Context
import com.smartisax.browser.platform.AndroidSystemLanguageGateway
import com.smartisax.browser.platform.LanguageSnapshot
import com.smartisax.browser.platform.SystemLanguageGateway

internal object LanguageContract {
    const val OPEN_SETTINGS_ACTION = "open_system_language_settings"
    const val SETTINGS_UNAVAILABLE = "language_settings_unavailable"
}

class LanguageController internal constructor(private val gateway: SystemLanguageGateway) {
    fun status(): LanguageState = gateway.snapshot().toState(ok = true)

    fun openSystemLanguageSettings(): LanguageState = try {
        val snapshot = gateway.snapshot()
        if (gateway.openSystemLanguageSettings()) {
            snapshot.toState(ok = true, action = LanguageContract.OPEN_SETTINGS_ACTION)
        } else {
            snapshot.toState(ok = false, error = LanguageContract.SETTINGS_UNAVAILABLE)
        }
    } catch (error: Exception) {
        LanguageState(
            ok = false,
            primaryTag = "",
            localeTags = emptyList(),
            error = error.toString(),
        )
    }

    private fun LanguageSnapshot.toState(
        ok: Boolean,
        action: String = "",
        error: String = "",
    ): LanguageState = LanguageState(ok, primaryTag, localeTags, action, error)

    companion object {
        @JvmStatic
        fun create(context: Context): LanguageController = LanguageController(AndroidSystemLanguageGateway(context))
    }
}
