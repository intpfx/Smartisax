package com.smartisax.browser.platform

import android.app.NotificationManager
import android.content.Context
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

        gateway.openWirelessDisplaySettings()
        val activity = shadowOf(context.applicationContext as android.app.Application).nextStartedActivity
        assertEquals(QuickControlsContract.WIRELESS_TNT_ACTIVITY, activity.component?.className)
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
        gateway.cancelNotification(999)
    }
}
