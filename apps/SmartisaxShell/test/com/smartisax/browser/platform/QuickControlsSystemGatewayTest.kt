package com.smartisax.browser.platform

import android.app.NotificationManager
import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.smartisax.browser.controls.QuickControlsContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class QuickControlsSystemGatewayTest {
    private lateinit var context: Context
    private lateinit var gateway: AndroidQuickControlsSystemGateway

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        gateway = AndroidQuickControlsSystemGateway(context)
    }

    @Test fun broadcastsAndActivitiesKeepExactActionsComponentsAndExtras() {
        gateway.broadcastState(QuickControlsContract.STATUSBAR_SWITCH_MOBILE_MODE, true)
        val broadcast = shadowOf(context.applicationContext as android.app.Application).broadcastIntents.last()
        assertEquals(QuickControlsContract.STATUSBAR_SWITCH_MOBILE_MODE, broadcast.action)
        assertTrue(broadcast.getBooleanExtra(QuickControlsContract.STATE_EXTRA, false))

        gateway.startProtectEyes(true)
        val service = shadowOf(context.applicationContext as android.app.Application).nextStartedService
        assertEquals(QuickControlsContract.PROTECT_EYES_ACTION, service.action)
        assertEquals(QuickControlsContract.SETTINGS_PACKAGE, service.component?.packageName)
        assertEquals(QuickControlsContract.PROTECT_EYES_COMPONENT, service.component?.className)
        assertEquals(1, service.getIntExtra(QuickControlsContract.PROTECT_EYES_TIMER_TYPE_EXTRA, -1))
        assertTrue(service.getBooleanExtra(QuickControlsContract.PROTECT_EYES_OPEN_EXTRA, false))

        gateway.openWirelessDisplaySettings()
        val activity = shadowOf(context.applicationContext as android.app.Application).nextStartedActivity
        assertEquals(QuickControlsContract.WIRELESS_TNT_ACTIVITY, activity.component?.className)

        gateway.startScreenRecorder(false)
        val recorder = shadowOf(context.applicationContext as android.app.Application).nextStartedActivity
        assertEquals(QuickControlsContract.SCREEN_RECORDER_PACKAGE, recorder.component?.packageName)
        assertEquals(QuickControlsContract.SCREEN_RECORDER_ACTIVITY, recorder.component?.className)
        assertFalse(recorder.getBooleanExtra(QuickControlsContract.SCREEN_RECORDER_SHOW_EXTRA, true))

        gateway.broadcast(QuickControlsContract.DND_UPDATE_ACTION)
        assertEquals(
            QuickControlsContract.DND_UPDATE_ACTION,
            shadowOf(context.applicationContext as android.app.Application).broadcastIntents.last().action,
        )
        gateway.broadcastAirplaneChanged(true)
        val airplane = shadowOf(context.applicationContext as android.app.Application).broadcastIntents.last()
        assertEquals(android.content.Intent.ACTION_AIRPLANE_MODE_CHANGED, airplane.action)
        assertTrue(airplane.getBooleanExtra(QuickControlsContract.STATE_EXTRA, false))
    }

    @Test fun notificationKeepsChannelBadgeOngoingAndCancelableContract() {
        gateway.showNotification(
            QuickControlsContract.KEEP_SCREEN_ON_NOTIFICATION_ID,
            QuickControlsContract.KEEP_SCREEN_ON_NOTIFICATION_TITLE,
            QuickControlsContract.KEEP_SCREEN_ON_NOTIFICATION_TEXT,
        )
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadow = shadowOf(manager)
        val channel = manager.getNotificationChannel(QuickControlsContract.NOTIFICATION_CHANNEL)
        assertFalse(channel.canShowBadge())
        assertTrue(shadow.getNotification(QuickControlsContract.KEEP_SCREEN_ON_NOTIFICATION_ID).flags and android.app.Notification.FLAG_ONGOING_EVENT != 0)
        gateway.cancelNotification(QuickControlsContract.KEEP_SCREEN_ON_NOTIFICATION_ID)
        assertEquals(null, shadow.getNotification(QuickControlsContract.KEEP_SCREEN_ON_NOTIFICATION_ID))
    }

    @Test fun ignoredProviderAndNotificationFailuresDoNotEscape() {
        gateway.callReadMode(true)
        gateway.setColorInversionDisabled()
        assertEquals(
            0,
            Settings.Secure.getInt(context.contentResolver, QuickControlsContract.COLOR_INVERSION_SETTING),
        )
        gateway.cancelNotification(999)
    }
}
