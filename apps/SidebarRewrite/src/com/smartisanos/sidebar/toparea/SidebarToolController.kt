package com.smartisanos.sidebar.toparea

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.graphics.Rect
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.WindowManager
import android.view.WindowManagerGlobal
import smartisanos.api.WindowManagerSmt

/** Android/OEM effect shell for the pure [TopToolPolicy]. */
internal class SidebarToolController(
    context: Context,
    private val showRecentPhoto: () -> Unit,
    private val dismissContent: () -> Unit,
    private val dismissDictionaryResult: () -> Unit,
    private val render: (TopToolState) -> Unit,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val windowManager = appContext.getSystemService(WindowManager::class.java)
    private var state = TopToolState()
    private var started = false

    private val pinReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_PIN_BUTTON_STATUS) return
            if (!intent.hasExtra(EXTRA_PIN_BUTTON_CHECKED)) return
            updateState(
                TopToolPolicy.pinChanged(
                    state,
                    intent.getBooleanExtra(EXTRA_PIN_BUTTON_CHECKED, false),
                ),
            )
        }
    }

    private val dictionaryObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) = syncDictionaryState()
    }

    fun start() {
        if (started) return
        runCatching {
            appContext.registerReceiver(pinReceiver, IntentFilter(ACTION_PIN_BUTTON_STATUS))
        }.onFailure { Log.w(TAG, "Unable to observe pin state", it) }
        runCatching {
            appContext.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(TRANSLATE_MODE_SETTING),
                false,
                dictionaryObserver,
            )
        }.onFailure { Log.w(TAG, "Unable to observe dictionary mode", it) }
        started = true
        syncDictionaryState()
        render(state)
    }

    fun stop() {
        if (!started) return
        runCatching { appContext.unregisterReceiver(pinReceiver) }
        runCatching { appContext.contentResolver.unregisterContentObserver(dictionaryObserver) }
        started = false
    }

    fun click(tool: TopToolKind) {
        val transition = TopToolPolicy.click(state, tool)
        updateState(transition.state)
        transition.effects.forEach(::execute)
    }

    fun contentVisibilityChanged(visible: Boolean) {
        updateState(TopToolPolicy.contentVisibilityChanged(state, visible))
    }

    fun dictionaryVisibilityChanged(visible: Boolean) {
        updateState(TopToolPolicy.dictionaryVisibilityChanged(state, visible))
    }

    private fun execute(effect: TopToolEffect) {
        when (effect) {
            TopToolEffect.PinCurrentTask -> pinCurrentTask()
            TopToolEffect.ShowRecentPhoto -> showRecentPhoto()
            TopToolEffect.DismissContent -> dismissContent()
            TopToolEffect.ShowDictionary -> showDictionary()
            TopToolEffect.DismissDictionary -> dismissDictionary()
        }
    }

    private fun pinCurrentTask() {
        Thread(
            {
                val pinned = runCatching {
                    appContext.contentResolver.call(
                        PIN_PROVIDER_URI,
                        METHOD_PIN_CURRENT_TASK,
                        null,
                        null,
                    )?.getString(RESULT_PINNED_PACKAGE).isNullOrEmpty().not()
                }.onFailure { Log.w(TAG, "Unable to pin the current task", it) }
                    .getOrDefault(false)
                mainHandler.post {
                    updateState(TopToolPolicy.pinChanged(state, pinned))
                }
            },
            "SidebarPinCurrentTask",
        ).start()
    }

    private fun showDictionary() {
        val succeeded = runCatching {
            val crop = Rect()
            WindowManagerSmt.getInstance().getThumbModeCrop(windowManager, crop)
            WindowManagerGlobal.getInstance().showFooDisplay(null, crop.centerX(), crop.centerY())
        }.onFailure { Log.e(TAG, "Unable to enter framework dictionary mode", it) }
            .isSuccess
        if (!succeeded) dictionaryVisibilityChanged(false)
    }

    private fun dismissDictionary() {
        runCatching { WindowManagerGlobal.getInstance().dismissFooDisplay() }
            .onFailure { Log.w(TAG, "Unable to dismiss framework dictionary mode", it) }
        dismissDictionaryResult()
    }

    private fun syncDictionaryState() {
        val showing = runCatching {
            WindowManagerGlobal.getInstance().isFooDisplayShowing()
        }.getOrElse {
            Settings.Global.getInt(appContext.contentResolver, TRANSLATE_MODE_SETTING, 0) == 2
        }
        dictionaryVisibilityChanged(showing)
        if (!showing) dismissDictionaryResult()
    }

    private fun updateState(next: TopToolState) {
        if (next == state) return
        state = next
        render(state)
    }

    private companion object {
        const val TAG = "SidebarTools"
        const val ACTION_PIN_BUTTON_STATUS = "action_pin_button_status"
        const val EXTRA_PIN_BUTTON_CHECKED = "pin_button_checked"
        const val TRANSLATE_MODE_SETTING = "tnt_translate_mode"
        const val METHOD_PIN_CURRENT_TASK = "pin_current_task"
        const val RESULT_PINNED_PACKAGE = "pinned_package"
        val PIN_PROVIDER_URI: Uri = Uri.parse("content://com.smartisanos.keyguard.pin.provider")
    }
}
