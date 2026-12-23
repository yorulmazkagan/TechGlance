package com.kagan.techglance.tech_glance

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import org.json.JSONObject
import java.time.LocalTime

/**
 * Widget'taki saatleri tazeler ve kaçan push'ları yakalar. RTC (WAKEUP değil) olduğu için telefonu
 * uyandırmaz; ekran zaten açılmışken çalışır.
 */
object Ticker {
    private const val STALE = 150 * 60 * 1000L

    fun schedule(context: Context) {
        val pi = PendingIntent.getBroadcast(context, 101, Intent(context, TickReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        context.getSystemService(AlarmManager::class.java).setInexactRepeating(AlarmManager.RTC,
            System.currentTimeMillis() + AlarmManager.INTERVAL_HALF_HOUR, AlarmManager.INTERVAL_HALF_HOUR, pi)
    }

    fun tick(context: Context) {
        NewsWidgetProvider.updateAll(context)
        val age = System.currentTimeMillis() - TgPrefs(context).lastSyncAt
        if (age > STALE && LocalTime.now().hour >= 7) Work.enqueueSync(context)
    }
}

class TickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Ticker.tick(context)
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                Notifier.ensureChannels(context)
                Ticker.schedule(context)
                NewsWidgetProvider.updateAll(context)
                Work.ensurePeriodic(context)
                Topics.sync(context)
            }
        }
    }
}

class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_BOOKMARK) return
        val item = runCatching { JSONObject(intent.getStringExtra("item") ?: "{}") }.getOrNull() ?: return
        val added = Store(context).toggleBookmark(item)
        val id = intent.getIntExtra("notification_id", 0)
        if (id != 0) context.getSystemService(NotificationManager::class.java).cancel(id)
        Toast.makeText(context, if (added) "Kaydedildi" else "Kayıttan çıkarıldı", Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val ACTION_BOOKMARK = "com.kagan.techglance.BOOKMARK"
    }
}
