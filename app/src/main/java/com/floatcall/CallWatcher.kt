package com.floatcall

import android.app.Notification
import android.content.res.Configuration
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class CallWatcher : NotificationListenerService() {
    private var callKey: String? = null

    override fun onListenerConnected() {
        try { activeNotifications?.forEach { handle(it) } } catch (e: Exception) { }
    }

    override fun onListenerDisconnected() {
        callKey = null
        Bubble.hide(applicationContext)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) { handle(sbn) }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.key == callKey) { callKey = null; Bubble.hide(applicationContext) }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Bubble.reclamp(applicationContext)
    }

    private fun handle(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        if (!Prefs.enabled(applicationContext)) return
        if (!sbn.isOngoing) return
        val n = sbn.notification ?: return
        val acts = (n.actions ?: emptyArray()).map { Act(it.title?.toString().orEmpty(), it.actionIntent) }
        val isCall = n.category == Notification.CATEGORY_CALL ||
            (KNOWN.contains(sbn.packageName) && acts.any { END.containsMatchIn(it.title) })
        if (!isCall) return
        val title = n.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: label(sbn.packageName)
            ?: getString(R.string.call_in_progress)
        callKey = sbn.key
        Bubble.show(applicationContext, CallInfo(sbn.key, sbn.packageName, title, n.`when`, n.contentIntent, acts))
    }

    private fun label(pkg: String): String? = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) { null }

    companion object {
        private val END = Regex("hang ?up|end call|leave|disconnect|decline|reject", RegexOption.IGNORE_CASE)
        private val KNOWN = setOf(
            "com.facebook.orca", "com.facebook.lite", "com.facebook.mlite", "com.whatsapp", "com.whatsapp.w4b",
            "org.telegram.messenger", "com.viber.voip", "com.skype.raider", "com.discord",
            "org.thoughtcrime.securesms", "com.google.android.apps.tachyon", "us.zoom.videomeetings",
            "jp.naver.line.android", "com.instagram.android"
        )
    }
}
