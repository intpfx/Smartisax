package com.smartisax.browser

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class PortalBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        if (!DevicePortalService.isAutoStartEnabled(context)) return
        try {
            DevicePortalService.requestStart(context.applicationContext, action)
        } catch (_: RuntimeException) {
        }
    }
}
