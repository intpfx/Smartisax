package com.smartisax.browser.platform

import android.content.Context
import android.content.Intent
import android.provider.Settings

internal data class LanguageSnapshot(
    val primaryTag: String,
    val localeTags: List<String>,
)

internal interface LanguageAndroidAccess {
    fun localeTags(): List<String>
    fun openSystemLanguageSettings()
}

internal class ContextLanguageAndroidAccess(context: Context) : LanguageAndroidAccess {
    private val context = context.applicationContext

    override fun localeTags(): List<String> = context.resources.configuration.locales
        .toLanguageTags()
        .split(',')
        .filter(String::isNotEmpty)

    override fun openSystemLanguageSettings() {
        context.startActivity(
            Intent(Settings.ACTION_LOCALE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

internal interface SystemLanguageGateway {
    fun snapshot(): LanguageSnapshot
    fun openSystemLanguageSettings(): Boolean
}

internal class AndroidSystemLanguageGateway internal constructor(
    private val access: LanguageAndroidAccess,
) : SystemLanguageGateway {
    internal constructor(context: Context) : this(ContextLanguageAndroidAccess(context.applicationContext))

    override fun snapshot(): LanguageSnapshot {
        val tags = access.localeTags()
        return LanguageSnapshot(tags.firstOrNull().orEmpty(), tags)
    }

    override fun openSystemLanguageSettings(): Boolean {
        access.openSystemLanguageSettings()
        return true
    }
}
