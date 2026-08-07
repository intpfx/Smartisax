package com.smartisanos.sidebar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.view.FooDisplayResultInfo
import com.smartisanos.sidebar.dictionary.DictionaryResultBridge

class DictionaryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action != ACTION_FOO_RESULT_DISMISS) return
        if (intent.getIntExtra(EXTRA_FOO_TYPE, -1) == RESULT_TYPE_SHOW) {
            @Suppress("DEPRECATION")
            val result = intent.getParcelableExtra<FooDisplayResultInfo>(EXTRA_FOO_INFO)
            DictionaryResultBridge.show(result)
        } else {
            DictionaryResultBridge.dismiss()
        }
    }

    private companion object {
        const val ACTION_FOO_RESULT_DISMISS = "smartisanos.intent.action.FOORESULT_DISMISS"
        const val EXTRA_FOO_TYPE = "msg_foo_type"
        const val EXTRA_FOO_INFO = "msg_foo_info"
        const val RESULT_TYPE_SHOW = 1
    }
}
