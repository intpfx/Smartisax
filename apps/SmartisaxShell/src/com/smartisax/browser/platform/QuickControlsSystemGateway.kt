package com.smartisax.browser.platform

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.UserManager
import android.provider.Settings
import com.smartisax.browser.ShellActivity
import com.smartisax.browser.controls.QuickControlsContract

internal interface QuickControlsSystemGateway {
    fun isSecureKeyguardLocked(): Boolean
    fun isUserUnlocked(): Boolean
    fun isPackageInstalled(packageName: String): Boolean
    fun broadcastState(action: String, enabled: Boolean)
    fun broadcast(action: String)
    fun broadcastAirplaneChanged(enabled: Boolean)
    fun startProtectEyes(enabled: Boolean)
    fun callReadMode(enabled: Boolean)
    fun setColorInversionDisabled()
    fun showNotification(id: Int, title: String, text: String)
    fun cancelNotification(id: Int)
    fun openWirelessDisplaySettings()
    fun startScreenRecorder(enabled: Boolean)
}

internal class AndroidQuickControlsSystemGateway(context: Context) : QuickControlsSystemGateway {
    private val context = context.applicationContext

    override fun isSecureKeyguardLocked(): Boolean = try {
        val manager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        manager?.isKeyguardLocked == true && manager.isKeyguardSecure
    } catch (_: Exception) {
        false
    }

    override fun isUserUnlocked(): Boolean = try {
        val manager = context.getSystemService(Context.USER_SERVICE) as? UserManager
        manager == null || manager.isUserUnlocked
    } catch (_: Exception) {
        true
    }

    override fun isPackageInstalled(packageName: String): Boolean = try {
        context.packageManager.getPackageInfo(packageName, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    override fun broadcastState(action: String, enabled: Boolean) {
        context.sendBroadcast(Intent(action).putExtra(QuickControlsContract.STATE_EXTRA, enabled))
    }

    override fun broadcast(action: String) {
        context.sendBroadcast(Intent(action))
    }

    override fun broadcastAirplaneChanged(enabled: Boolean) {
        context.sendBroadcast(Intent(Intent.ACTION_AIRPLANE_MODE_CHANGED).putExtra(QuickControlsContract.STATE_EXTRA, enabled))
    }

    override fun startProtectEyes(enabled: Boolean) {
        val intent = Intent(QuickControlsContract.PROTECT_EYES_ACTION)
            .setComponent(ComponentName(QuickControlsContract.SETTINGS_PACKAGE, QuickControlsContract.PROTECT_EYES_COMPONENT))
            .putExtra(QuickControlsContract.PROTECT_EYES_OPEN_EXTRA, true)
            .putExtra(
                QuickControlsContract.PROTECT_EYES_TIMER_TYPE_EXTRA,
                if (enabled) QuickControlsContract.PROTECT_EYES_ENABLE_TIMER_TYPE
                else QuickControlsContract.PROTECT_EYES_DISABLE_TIMER_TYPE,
            )
        context.startService(intent)
    }

    override fun callReadMode(enabled: Boolean) {
        try {
            context.contentResolver.call(
                Uri.parse(QuickControlsContract.READ_MODE_URI),
                QuickControlsContract.READ_MODE_METHOD,
                enabled.toString(),
                null,
            )
        } catch (_: Exception) {
            // Legacy provider failures are ignored.
        }
    }

    override fun setColorInversionDisabled() {
        Settings.Secure.putInt(
            context.contentResolver,
            QuickControlsContract.COLOR_INVERSION_SETTING,
            0,
        )
    }

    override fun showNotification(id: Int, title: String, text: String) {
        try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                QuickControlsContract.NOTIFICATION_CHANNEL,
                QuickControlsContract.NOTIFICATION_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW,
            )
            channel.setShowBadge(false)
            manager.createNotificationChannel(channel)
            val intent = Intent(context, ShellActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val pendingIntent = PendingIntent.getActivity(
                context,
                id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = Notification.Builder(context, QuickControlsContract.NOTIFICATION_CHANNEL)
                .setContentTitle(title)
                .setContentText(text)
                .setSmallIcon(context.applicationInfo.icon)
                .setContentIntent(pendingIntent)
                .setShowWhen(false)
                .setAutoCancel(false)
                .setOngoing(true)
                .build()
            manager.notify(id, notification)
        } catch (_: Exception) {
            // Legacy notification failures are ignored.
        }
    }

    override fun cancelNotification(id: Int) {
        try {
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.cancel(id)
        } catch (_: Exception) {
            // Legacy notification failures are ignored.
        }
    }

    override fun openWirelessDisplaySettings() {
        context.startActivity(
            Intent()
                .setClassName(QuickControlsContract.SETTINGS_PACKAGE, QuickControlsContract.WIRELESS_TNT_ACTIVITY)
                .addCategory(Intent.CATEGORY_DEFAULT)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    override fun startScreenRecorder(enabled: Boolean) {
        context.startActivity(
            Intent()
                .setComponent(
                    ComponentName(
                        QuickControlsContract.SCREEN_RECORDER_PACKAGE,
                        QuickControlsContract.SCREEN_RECORDER_ACTIVITY,
                    ),
                )
                .putExtra(QuickControlsContract.SCREEN_RECORDER_SHOW_EXTRA, enabled)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
