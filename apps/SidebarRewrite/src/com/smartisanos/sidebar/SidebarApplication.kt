package com.smartisanos.sidebar

import android.app.Application
import android.provider.Settings

class SidebarApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Settings.Global.putInt(contentResolver, "sidebar_innerdrag_state", 0)
        Settings.Global.putInt(contentResolver, "innerdrag_icon_state", 0)
        Settings.System.putInt(contentResolver, "font_lookup_switch", 0)
    }
}
