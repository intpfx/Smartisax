package com.smartisanos.sidebar

import android.app.Service
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.UserManager
import com.smartisanos.sidebar.core.SidebarEvent
import com.smartisanos.sidebar.core.SidebarStore

class SidebarService : Service() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var runtime: AndroidSidebarRuntime
    private lateinit var store: SidebarStore

    override fun onCreate() {
        super.onCreate()
        runtime = AndroidSidebarRuntime(applicationContext, mainHandler)
        store = SidebarStore(effectHandler = runtime)
        runtime.bindDispatcher(::dispatch)

        val userManager = getSystemService(UserManager::class.java)
        dispatch(SidebarEvent.ServiceCreated(userUnlocked = userManager?.isUserUnlocked != false))
    }

    override fun onBind(intent: Intent?): IBinder = runtime.appBinder

    override fun onDestroy() {
        runtime.destroy()
        super.onDestroy()
    }

    private fun dispatch(event: SidebarEvent) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            store.dispatch(event)
        } else {
            mainHandler.post { store.dispatch(event) }
        }
    }
}
