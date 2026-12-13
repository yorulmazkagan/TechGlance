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
            "sync" -> Work.enqueueSync(this)
            "breaking" -> {
                if (prefs.breakingEnabled) Notifier.breaking(this, data)
                Work.enqueueSync(this)
            }
            "briefing" -> {
                val store = Store(this)
                val entry = store.briefingFromPush(data)
                store.saveBriefing(entry)
                if (prefs.briefingEnabled) Notifier.briefing(this, entry)
                Work.enqueueSync(this)
            }
            "ondemand_ready" -> data["request_id"]?.let { Work.fetchResult(this, it) }
        }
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
