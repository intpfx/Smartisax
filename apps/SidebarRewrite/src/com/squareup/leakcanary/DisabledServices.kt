package com.squareup.leakcanary

import android.app.Service
import android.content.Intent
import android.os.IBinder

open class DisabledLeakService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}

class DisplayLeakService : DisabledLeakService()

class SmartisanLeakService : DisabledLeakService()
