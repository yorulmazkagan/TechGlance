package com.kagan.techglance.tech_glance

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

object Alarms {
    private val times = listOf(LocalTime.of(10, 15), LocalTime.of(22, 15))

    fun scheduleNext(context: Context) {
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        val next = (0..1).flatMap { day -> times.map { ZonedDateTime.of(LocalDate.now(zone).plusDays(day.toLong()), it, zone) } }
            .first { it.isAfter(now) }
        val pi = PendingIntent.getBroadcast(context, 100, Intent(context, BriefingAlarmReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        context.getSystemService(AlarmManager::class.java)
            .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), pi)
    }

    fun slotNow(): String = if (LocalTime.now().hour < 16) "morning" else "evening"
}

class BriefingAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val date = Store.today()
        val slot = Alarms.slotNow()
        if (!Store(context).hasBriefing(date, slot)) Work.checkBriefing(context, date, slot)
        Alarms.scheduleNext(context)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                Notifier.ensureChannels(context)
                Alarms.scheduleNext(context)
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
