package com.kagan.techglance.tech_glance

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class TgMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val type = data["type"] ?: return
        val prefs = TgPrefs(this)
        prefs.recordPush(type)
        when (type) {
            "sync" -> syncNow()
            "breaking" -> {
                if (prefs.breakingEnabled && prefs.takeAlertSlot(Store.today())) Notifier.alert(this, data)
                syncNow()
            }
            // Brifing sessizdir: yalnızca uygulamadaki sekmeye kaydedilir.
            "briefing", "briefing_ready" -> {
                val store = Store(this)
                store.saveBriefing(store.briefingFromPush(data))
                FeedSync.notifyApp()
                syncNow()
            }
            "ondemand_ready" -> data["request_id"]?.let { Work.fetchResult(this, it) }
        }
    }

    /** Bu metot zaten arka plan iş parçacığında çalışır; işi kuyruğa atmak MIUI'de saatlerce gecikebiliyordu. */
    private fun syncNow() {
        if (FeedSync.run(this) == "error") Work.enqueueSync(this)
    }

    override fun onNewToken(token: String) {
        Topics.sync(this, force = true)
    }
}

object Topics {
    fun available(context: Context): Boolean = FirebaseApp.getApps(context).isNotEmpty()

    fun sync(context: Context, force: Boolean = false) {
        if (!available(context)) return
        val prefs = TgPrefs(context)
        val wanted = prefs.topic
        val current = prefs.subscribedTopic
        if (!force && wanted == current) return
        val messaging = FirebaseMessaging.getInstance()
        if (current.isNotEmpty() && current != wanted) messaging.unsubscribeFromTopic(current)
        if (wanted.isEmpty()) {
            prefs.subscribedTopic = ""
            return
        }
        messaging.subscribeToTopic(wanted).addOnCompleteListener { task ->
            prefs.subscribedTopic = if (task.isSuccessful) wanted else ""
        }
    }
}
