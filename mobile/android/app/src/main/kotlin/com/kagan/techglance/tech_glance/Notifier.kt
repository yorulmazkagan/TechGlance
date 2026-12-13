package com.kagan.techglance.tech_glance

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import org.json.JSONObject

object Notifier {
    const val CH_BRIEFING = "briefing"
    const val CH_BREAKING = "breaking"
    const val CH_RESULT = "ondemand"
    const val CH_SYSTEM = "system"
    private const val GROUP_BRIEFING = "tg_briefing"

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(listOf(
            NotificationChannel(CH_BRIEFING, "Brifing", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "Sabah 10:00 ve akşam 22:00 özetleri" },
            NotificationChannel(CH_BREAKING, "Son dakika", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "Çok önemli gelişmeler, günde en çok bir kez" },
            NotificationChannel(CH_RESULT, "Özet hazır", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "İstediğin bağlantı özetleri" },
            NotificationChannel(CH_SYSTEM, "Sistem", NotificationManager.IMPORTANCE_LOW)
                .apply { description = "Hatalar ve durum mesajları" },
        ))
    }

    fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openUrl(context: Context, url: String, code: Int): PendingIntent {
        val intent = if (url.startsWith("http")) {
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
        } else {
            Intent(context, MainActivity::class.java)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(context, code, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun openApp(context: Context, code: Int): PendingIntent =
        PendingIntent.getActivity(context, code, Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun bookmarkAction(context: Context, item: JSONObject, notificationId: Int): Notification.Action {
        val intent = Intent(context, ActionReceiver::class.java)
            .setAction(ActionReceiver.ACTION_BOOKMARK)
            .putExtra("item", item.toString())
            .putExtra("notification_id", notificationId)
        val pi = PendingIntent.getBroadcast(context, notificationId, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Action.Builder(icon(context), "Sonra oku", pi).build()
    }

    private fun icon(context: Context): Icon = Icon.createWithResource(context, R.drawable.ic_stat_tg)

    private fun post(context: Context, id: Int, notification: Notification) {
        if (!allowed(context)) return
        context.getSystemService(NotificationManager::class.java).notify(id, notification)
    }

    private fun base(context: Context, channel: String, title: String, text: String): Notification.Builder =
        Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_tg)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setColor(0xFF448AFF.toInt())

    fun briefing(context: Context, entry: JSONObject) {
        val items = entry.optJSONArray("items") ?: return
        val label = if (entry.optString("slot") == "morning") "Sabah brifingi" else "Akşam brifingi"
        val baseId = (entry.optString("date") + entry.optString("slot")).hashCode() and 0x0FFFFFFF
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val id = baseId + i + 1
            val text = listOf(item.optString("what"), item.optString("why")).filter { it.isNotBlank() }.joinToString("\n")
            val n = base(context, CH_BRIEFING, item.optString("title"), text)
                .setSubText(label)
                .setGroup(GROUP_BRIEFING)
                .setContentIntent(openUrl(context, item.optString("url"), id))
                .addAction(bookmarkAction(context, toBookmark(item), id))
                .addAction(Notification.Action.Builder(icon(context), "Uygulamada aç", openApp(context, id + 50_000)).build())
                .build()
            post(context, id, n)
        }
        val summary = Notification.Builder(context, CH_BRIEFING)
            .setSmallIcon(R.drawable.ic_stat_tg)
            .setContentTitle(label)
            .setGroup(GROUP_BRIEFING)
            .setGroupSummary(true)
            .setAutoCancel(true)
            .setContentIntent(openApp(context, baseId))
            .build()
        post(context, baseId, summary)
    }

    fun breaking(context: Context, data: Map<String, String>) {
        val url = data["u"] ?: ""
        val id = (data["id"] ?: url).hashCode() and 0x0FFFFFFF
        val item = JSONObject().put("id", data["id"] ?: "").put("title", data["t"] ?: "")
            .put("summary", data["s"] ?: "").put("url", url)
        val n = base(context, CH_BREAKING, data["t"] ?: "Son dakika", data["s"] ?: "")
            .setSubText("Son dakika")
            .setContentIntent(openUrl(context, url, id))
            .addAction(bookmarkAction(context, item, id))
            .build()
        post(context, id, n)
    }

    fun result(context: Context, result: JSONObject) {
        val id = result.optString("request_id").hashCode() and 0x0FFFFFFF
        val ok = result.optString("status") == "ok"
        val title = if (ok) result.optString("title") else "Özet alınamadı"
        val text = if (ok) {
            val details = result.optJSONArray("details")
            val bullets = if (details == null) "" else (0 until details.length()).joinToString("\n") { "• " + details.optString(it) }
            listOf(result.optString("summary"), bullets).filter { it.isNotBlank() }.joinToString("\n")
        } else {
            result.optString("error")
        }
        val n = base(context, CH_RESULT, title, text)
            .setSubText("Özet hazır")
            .setContentIntent(openApp(context, id))
            .addAction(Notification.Action.Builder(icon(context), "Kaynağı aç", openUrl(context, result.optString("url"), id + 1)).build())
            .build()
        post(context, id, n)
    }

    fun system(context: Context, title: String, text: String) {
        post(context, 7, base(context, CH_SYSTEM, title, text).setContentIntent(openApp(context, 7)).build())
    }

    private fun toBookmark(item: JSONObject): JSONObject = JSONObject()
        .put("id", item.optString("id"))
        .put("title", item.optString("title"))
        .put("summary", item.optString("what"))
        .put("url", item.optString("url"))
}
