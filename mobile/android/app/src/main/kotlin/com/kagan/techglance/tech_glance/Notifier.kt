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
    const val CH_BREAKING = "breaking"
    const val CH_RESULT = "ondemand"
    const val CH_SYSTEM = "system"

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel("briefing")
        nm.createNotificationChannels(listOf(
            NotificationChannel(CH_BREAKING, "Çok önemli gelişme", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "Yalnızca gerçekten büyük olaylar; çoğu gün hiç gelmez" },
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

    private fun openApp(context: Context, code: Int, tab: Int = 0): PendingIntent =
        PendingIntent.getActivity(context, code, Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_TAB, tab)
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
            .setColor(0xFFB14CFF.toInt())

    fun alert(context: Context, data: Map<String, String>) {
        val url = data["u"] ?: ""
        val title = data["t"] ?: return
        val body = data["s"] ?: ""
        val id = (data["id"] ?: url).hashCode() and 0x0FFFFFFF
        val item = JSONObject().put("id", data["id"] ?: "").put("title", title).put("summary", body).put("url", url)
        // Afiş çizilemezse düz metin bildirimi yine gösterilir.
        val banner = runCatching { Banner.draw(context, title, body) }.getOrNull()
        val builder = base(context, CH_BREAKING, title, body)
        if (banner != null) {
            builder.setStyle(Notification.BigPictureStyle().bigPicture(banner)
                .setBigContentTitle("Çok önemli gelişme")
                .setSummaryText("")
                .setContentDescription("$title. $body"))
        }
        post(context, id, builder
            .setContentIntent(openUrl(context, url, id))
            .addAction(bookmarkAction(context, item, id))
            .build())
    }

    fun result(context: Context, result: JSONObject) {
        val id = result.optString("request_id").hashCode() and 0x0FFFFFFF
        val ok = result.optString("status") == "ok"
        val title = if (ok) result.optString("title") else "Özet alınamadı"
        val text = if (ok) result.optString("summary") else result.optString("error")
        val n = base(context, CH_RESULT, title, text)
            .setSubText("Özet hazır")
            .setContentIntent(openApp(context, id, tab = 2))
            .addAction(Notification.Action.Builder(icon(context), "Kaynağı aç", openUrl(context, result.optString("url"), id + 1)).build())
            .build()
        post(context, id, n)
    }

    fun system(context: Context, title: String, text: String) {
        post(context, 7, base(context, CH_SYSTEM, title, text).setContentIntent(openApp(context, 7)).build())
    }
}
