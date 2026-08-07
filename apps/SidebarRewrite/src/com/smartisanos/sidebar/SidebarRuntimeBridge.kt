package com.smartisanos.sidebar

import android.os.Bundle

internal object SidebarRuntimeBridge {
    private var handler: ((String, String?, Bundle?) -> Unit)? = null

    fun install(newHandler: (String, String?, Bundle?) -> Unit) {
        handler = newHandler
    }

    fun clear() {
        handler = null
    }

    fun call(method: String, argument: String?, extras: Bundle?) {
        handler?.invoke(method, argument, extras)
    }
}
