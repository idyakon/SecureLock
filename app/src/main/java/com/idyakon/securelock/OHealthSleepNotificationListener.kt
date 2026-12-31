package com.idyakon.securelock

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class OHealthSleepNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        sbn ?: return

        // Restrict processing to the official international OHealth package.
        if (sbn.packageName != OHEALTH_PACKAGE) return

        val extras = sbn.notification.extras
        val notificationText = buildList {
            extras.getCharSequence("android.title")?.let(::add)
            extras.getCharSequence("android.text")?.let(::add)
            extras.getCharSequence("android.bigText")?.let(::add)
            extras.getCharSequenceArray("android.textLines")?.forEach { add(it) }
        }.joinToString(" ").lowercase()

        // Require both parts of the known sleep/pause notification.
        if (!notificationText.contains(SLEEP_PHRASE) ||
            !notificationText.contains(PAUSE_PHRASE)
        ) return

        val admin = ComponentName(this, LockAdminReceiver::class.java)
        val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isAdminActive(admin)) return

        // A notification can be updated several times. Lock only once per posted instance.
        val notificationId = "${sbn.key}|${sbn.postTime}"
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(LAST_NOTIFICATION, null) == notificationId) return

        prefs.edit().putString(LAST_NOTIFICATION, notificationId).apply()
        dpm.lockNow()
    }

    companion object {
        private const val OHEALTH_PACKAGE = "com.heytap.health.international"
        private const val SLEEP_PHRASE = "кажется, вы заснули"
        private const val PAUSE_PHRASE = "воспроизведение музыки приостановлено"
        private const val PREFS_NAME = "sleep_notification_state"
        private const val LAST_NOTIFICATION = "last_processed_notification"
    }
}