package com.smartisanos.sidebar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.graphics.Point
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.IRemoteCallback
import android.os.ServiceManager
import android.provider.Settings
import android.util.Log
import android.view.MagnificationSpecSmt
import android.view.WindowManager
import com.android.internal.sidebar.ISidebarService
import com.smartisanos.sidebar.core.FrameworkRegistrationPolicy
import com.smartisanos.sidebar.core.FrameworkRegistrationState
import com.smartisanos.sidebar.core.FrameworkRegistrationStatus
import com.smartisanos.sidebar.core.MagnificationPlan
import com.smartisanos.sidebar.core.MagnificationPlanner
import com.smartisanos.sidebar.core.ScreenGeometry
import com.smartisanos.sidebar.core.SidebarEffect
import com.smartisanos.sidebar.core.SidebarEffectHandler
import com.smartisanos.sidebar.core.SidebarEvent
import com.smartisanos.sidebar.core.SidebarMode
import smartisanos.api.WindowManagerSmt
import smartisanos.app.sidebar.IAppSidebarService

internal class AndroidSidebarRuntime(
    private val context: Context,
    private val mainHandler: Handler,
) : SidebarEffectHandler {
    private lateinit var dispatch: (SidebarEvent) -> Unit
    private val windowHost = SidebarWindowHost(context)
    private val frameworkCallback = SidebarFrameworkCallback(::dispatchEvent, windowHost)
    private val lastSpec = MagnificationSpecSmt.obtain()
    private var userUnlockReceiver: BroadcastReceiver? = null
    private var conditionReceiver: BroadcastReceiver? = null
    private var accessibilityObserver: ContentObserver? = null
    private var frameworkRegistrationState = FrameworkRegistrationState()
    private var frameworkRegistrationGeneration = 0
    private var initialized = false
    private var backupMode = false
    private var animationInProgress = false
    private var animationGeneration = 0
    private val environmentReader = AndroidZoomEnvironmentReader(
        context = context,
        isAnimating = { animationInProgress },
        isBackupMode = { backupMode },
    )

    val appBinder: IAppSidebarService.Stub = object : IAppSidebarService.Stub() {
        override fun requestZoom(mode: Int, reason: Int) {
            val requestedMode = SidebarMode.entries.firstOrNull { it.wireValue == mode } ?: return
            dispatchEvent(
                SidebarEvent.ZoomRequested(
                    mode = requestedMode,
                    reason = reason,
                    environment = environmentReader.read(),
                ),
            )
        }

        override fun requestGetSidebarData(): MagnificationSpecSmt = lastSpec
    }

    fun bindDispatcher(dispatcher: (SidebarEvent) -> Unit) {
        dispatch = dispatcher
    }

    override fun handle(effect: SidebarEffect, dispatch: (SidebarEvent) -> Unit) {
        when (effect) {
            is SidebarEffect.WriteGlobalInt -> Settings.Global.putInt(
                context.contentResolver,
                effect.key,
                effect.value,
            )

            SidebarEffect.RegisterUserUnlockReceiver -> registerUserUnlockReceiver()
            SidebarEffect.UnregisterUserUnlockReceiver -> unregisterUserUnlockReceiver()
            SidebarEffect.InitializeRuntime -> initializeRuntime()
            is SidebarEffect.RecordZoomRejected -> Log.i(TAG, "Zoom rejected: ${effect.reason}")
            is SidebarEffect.RequestMagnification -> requestMagnification(effect)
            is SidebarEffect.RenderMode -> windowHost.render(effect.mode)
            is SidebarEffect.SendPackageBroadcast -> context.sendBroadcast(
                Intent(effect.action)
                    .setPackage(effect.packageName)
                    .addFlags(FLAG_RECEIVER_SM_USER_AWARE),
            )

            SidebarEffect.StopTransientObservers -> windowHost.dismissContent()
        }
    }

    fun destroy() {
        SidebarRuntimeBridge.clear()
        unregisterUserUnlockReceiver()
        conditionReceiver?.let(::unregisterReceiverSafely)
        conditionReceiver = null
        accessibilityObserver?.let(context.contentResolver::unregisterContentObserver)
        accessibilityObserver = null
        frameworkRegistrationState = FrameworkRegistrationPolicy.stop(frameworkRegistrationState)
        frameworkRegistrationGeneration += 1
        windowHost.destroy()
    }

    private fun initializeRuntime() {
        if (initialized) return
        SidebarRuntimeBridge.install(::handleProviderCall)
        windowHost.attachHidden()
        registerConditionReceiver()
        registerAccessibilityObserver()
        attemptFrameworkRegistration()
        initialized = true
        dispatchEvent(SidebarEvent.RuntimeInitialized)
    }

    private fun handleProviderCall(method: String, argument: String?, extras: Bundle?) {
        mainHandler.post {
            when (method) {
                "METHOD_TOP_SHARE_REQUEST" -> windowHost.showGlobalShare(Intent())
                "METHOD_TEXT_BOOM_REQUEST_ENTER" -> when (argument) {
                    "ACTION_DRAG_ENTERED" -> {
                        windowHost.showGlobalShare(Intent())
                        dispatchEvent(
                            SidebarEvent.ZoomRequested(
                                mode = SidebarMode.RIGHT,
                                reason = 0,
                                environment = environmentReader.read(),
                            ),
                        )
                    }

                    "ACTION_DRAG_ENDED" -> windowHost.dismissContent()
                }

                "MAIL_LETTER_EDIT_VIEW_DISPLAYED" -> windowHost.dismissContent()
            }
        }
    }

    private fun attemptFrameworkRegistration() {
        if (frameworkRegistrationState.status != FrameworkRegistrationStatus.PENDING) return
        val generation = frameworkRegistrationGeneration
        val attempt = frameworkRegistrationState.attempts + 1
        val sidebarService = ISidebarService.Stub.asInterface(ServiceManager.getService("sidebar"))
        val succeeded = sidebarService != null && runCatching {
            sidebarService.registerSidebar(frameworkCallback)
        }.onFailure {
            Log.w(TAG, "Framework callback registration attempt $attempt failed", it)
        }.isSuccess

        val transition = FrameworkRegistrationPolicy.afterAttempt(
            state = frameworkRegistrationState,
            succeeded = succeeded,
        )
        frameworkRegistrationState = transition.state
        when {
            succeeded -> Log.i(TAG, "Framework callback registered on attempt $attempt")
            transition.retryAfterMillis != null -> {
                Log.w(TAG, "Framework sidebar service unavailable on attempt $attempt; retrying")
                mainHandler.postDelayed(
                    {
                        if (
                            generation == frameworkRegistrationGeneration &&
                            frameworkRegistrationState.status == FrameworkRegistrationStatus.PENDING
                        ) {
                            attemptFrameworkRegistration()
                        }
                    },
                    transition.retryAfterMillis,
                )
            }

            else -> Log.e(TAG, "Framework callback registration exhausted after $attempt attempts")
        }
    }

    private fun requestMagnification(effect: SidebarEffect.RequestMagnification) {
        val plan = MagnificationPlanner.plan(readGeometry(), effect.mode, effect.animate)
        val spec = plan.toOemSpec(
            callback = if (effect.animate) animationCallback(effect.mode) else null,
        )
        if (effect.animate) markAnimationStarted()

        val succeeded = runCatching { WindowManagerSmt.setMagnificationSpecSmt(context, spec) }
            .onFailure { Log.e(TAG, "Unable to apply magnification", it) }
            .getOrDefault(false)
        if (!succeeded) {
            markAnimationFinished()
            return
        }

        lastSpec.setTo(spec)
        Settings.Global.putInt(context.contentResolver, "side_bar_zoom_type", plan.mode.wireValue)
        when {
            plan.mode != SidebarMode.HIDDEN -> dispatchEvent(
                SidebarEvent.FrameworkEntered(plan.mode, animate = plan.animate),
            )

            !plan.animate -> dispatchEvent(SidebarEvent.FrameworkExited(animate = false))
        }
    }

    private fun MagnificationPlan.toOemSpec(callback: IRemoteCallback?): MagnificationSpecSmt {
        var spec = MagnificationSpecSmt.obtain().type(mode.wireValue)
        if (mode != SidebarMode.HIDDEN) {
            spec = spec.offsetXY(offsetX, offsetY).scale(scale)
        }
        spec = spec
            .anim(animate, durationMillis)
            .cropRect(Rect(crop.left, crop.top, crop.right, crop.bottom))
        return if (callback == null) spec else spec.animCallback(callback)
    }

    private fun animationCallback(mode: SidebarMode): IRemoteCallback = object : IRemoteCallback.Stub() {
        override fun sendResult(data: Bundle?) {
            markAnimationFinished()
            if (mode == SidebarMode.HIDDEN) {
                dispatchEvent(SidebarEvent.FrameworkExited(animate = true))
            }
        }
    }

    private fun markAnimationStarted() {
        animationInProgress = true
        val generation = ++animationGeneration
        mainHandler.postDelayed(
            {
                if (animationGeneration == generation) animationInProgress = false
            },
            ANIMATION_TIMEOUT_MILLIS,
        )
    }

    private fun markAnimationFinished() {
        animationInProgress = false
        animationGeneration += 1
    }

    @Suppress("DEPRECATION")
    private fun readGeometry(): ScreenGeometry {
        val windowManager = context.getSystemService(WindowManager::class.java)
        val size = Point()
        windowManager.defaultDisplay.getRealSize(size)
        val width = minOf(size.x, size.y)
        val height = maxOf(size.x, size.y)
        return ScreenGeometry(
            widthPx = width,
            heightPx = height,
            sidebarWidthPx = context.resources.getDimensionPixelSizeByName(
                "side_area_root_width",
                FALLBACK_SIDEBAR_WIDTH_PX,
            ),
        )
    }

    private fun registerUserUnlockReceiver() {
        if (userUnlockReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                dispatchEvent(SidebarEvent.UserUnlocked)
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_USER_UNLOCKED))
        userUnlockReceiver = receiver
    }

    private fun unregisterUserUnlockReceiver() {
        userUnlockReceiver?.let(::unregisterReceiverSafely)
        userUnlockReceiver = null
    }

    private fun registerConditionReceiver() {
        if (conditionReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    ACTION_KEYGUARD_SHOW -> dispatchEvent(SidebarEvent.KeyguardChanged(true))
                    ACTION_KEYGUARD_DISMISS -> dispatchEvent(SidebarEvent.KeyguardChanged(false))
                    ACTION_BACKUP_MODE -> {
                        backupMode = intent.getBooleanExtra(BACKUP_MODE_KEY, false)
                        if (backupMode) {
                            dispatchEvent(
                                SidebarEvent.ZoomRequested(
                                    mode = SidebarMode.HIDDEN,
                                    reason = 0,
                                    environment = environmentReader.read(),
                                ),
                            )
                        }
                    }
                }
            }
        }
        context.registerReceiver(
            receiver,
            IntentFilter().apply {
                addAction(ACTION_KEYGUARD_SHOW)
                addAction(ACTION_KEYGUARD_DISMISS)
                addAction(ACTION_BACKUP_MODE)
            },
        )
        conditionReceiver = receiver
    }

    private fun unregisterReceiverSafely(receiver: BroadcastReceiver) {
        runCatching { context.unregisterReceiver(receiver) }
    }

    private fun registerAccessibilityObserver() {
        if (accessibilityObserver != null) return
        val observer = object : ContentObserver(mainHandler) {
            override fun onChange(selfChange: Boolean) {
                dispatchEvent(
                    SidebarEvent.AccessibilityServicesChanged(
                        enabled = Settings.Secure.getInt(
                            context.contentResolver,
                            Settings.Secure.ACCESSIBILITY_ENABLED,
                            0,
                        ) == 1,
                    ),
                )
            }
        }
        context.contentResolver.registerContentObserver(
            Settings.Secure.getUriFor(ENABLED_ACCESSIBILITY_SERVICES),
            false,
            observer,
        )
        accessibilityObserver = observer
    }

    private fun dispatchEvent(event: SidebarEvent) {
        if (::dispatch.isInitialized) dispatch(event)
    }

    private companion object {
        const val TAG = "SidebarKotlin"
        const val FLAG_RECEIVER_SM_USER_AWARE = 128
        const val FALLBACK_SIDEBAR_WIDTH_PX = 273
        const val ANIMATION_TIMEOUT_MILLIS = 500L
        const val ACTION_KEYGUARD_SHOW = "action_keyguard_on"
        const val ACTION_KEYGUARD_DISMISS = "action_keyguard_to_dismiss"
        const val ACTION_BACKUP_MODE = "com.smartisanos.backup.ACTIVE"
        const val BACKUP_MODE_KEY = "smartisanos_backup_is_active"
        const val ENABLED_ACCESSIBILITY_SERVICES = "enabled_accessibility_services"
    }
}

internal fun android.content.res.Resources.getDimensionPixelSizeByName(
    name: String,
    fallback: Int,
): Int {
    val identifier = getIdentifier(name, "dimen", "com.smartisanos.sidebar")
    return if (identifier == 0) fallback else getDimensionPixelSize(identifier)
}
