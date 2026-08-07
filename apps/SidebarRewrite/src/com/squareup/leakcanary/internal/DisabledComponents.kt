package com.squareup.leakcanary.internal

import android.app.Activity
import android.app.Service
import android.content.Intent
import android.os.IBinder

class HeapAnalyzerService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}

class DisplayLeakActivity : Activity()
