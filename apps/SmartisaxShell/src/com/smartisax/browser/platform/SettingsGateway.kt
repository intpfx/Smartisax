package com.smartisax.browser.platform

import android.content.ContentResolver
import android.content.Context
import android.provider.Settings

internal interface SettingsGateway {
    fun isWirelessAdbEnabled(): Boolean
    fun setWirelessAdbEnabled(enabled: Boolean)
}

internal class AndroidSettingsGateway(
    private val resolver: ContentResolver,
) : SettingsGateway {
    constructor(context: Context) : this(context.contentResolver)

    override fun isWirelessAdbEnabled(): Boolean =
        Settings.Global.getInt(resolver, WirelessAdbContract.SETTING_KEY, 0) == 1

    override fun setWirelessAdbEnabled(enabled: Boolean) {
        Settings.Global.putInt(resolver, WirelessAdbContract.SETTING_KEY, if (enabled) 1 else 0)
    }
}
