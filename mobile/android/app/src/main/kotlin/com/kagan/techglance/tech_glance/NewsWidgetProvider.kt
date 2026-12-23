package com.kagan.techglance.tech_glance

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

class NewsWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    override fun onEnabled(context: Context) {
        Ticker.schedule(context)
        Work.enqueueSync(context)
    }

    companion object {
        private const val MAX_ITEMS = 20
        private val clock = DateTimeFormatter.ofPattern("HH:mm")

        private val dayMonth = DateTimeFormatter.ofPattern("dd.MM")

        /** Bugünse saat, değilse tarih. "5 dk önce" gibi yazılar widget çizildikten sonra yanlış kalıyordu. */
        private fun timeLabel(published: Long, now: Long): String {
            val zone = ZoneId.systemDefault()
            val time = Instant.ofEpochMilli(published).atZone(zone)
            val days = ChronoUnit.DAYS.between(time.toLocalDate(), Instant.ofEpochMilli(now).atZone(zone).toLocalDate())
            return when {
                days <= 0L -> clock.format(time)
                days == 1L -> "dün"
                else -> dayMonth.format(time)
            }
        }

        private fun header(prefs: TgPrefs): String {
            if (System.currentTimeMillis() < prefs.busyUntil) return "yenileniyor…"
            val result = prefs.lastSyncResult
            return when {
                !prefs.configured -> "ayar gerekli"
                prefs.lastSyncAt == 0L -> ""
                result == "error" -> "bağlantı yok"
                result == "http_401" || result == "http_403" -> "token hatası"
                result.startsWith("http_") || result == "bad_json" -> "sunucu hatası"
                else -> "kontrol " + clock.format(Instant.ofEpochMilli(prefs.lastSyncAt).atZone(ZoneId.systemDefault()))
            }
        }

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            manager.getAppWidgetIds(ComponentName(context, NewsWidgetProvider::class.java))
                .forEach { update(context, manager, it) }
        }

        fun update(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val pkg = context.packageName
            val store = Store(context)
            val views = RemoteViews(pkg, R.layout.widget_layout)
            val builder = RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(true).setViewTypeCount(1)
            val now = System.currentTimeMillis()
            for (item in store.widgetItems(MAX_ITEMS)) {
                val row = RemoteViews(pkg, R.layout.widget_item)
                val published = Store.publishedMillis(item)
                val time = if (published == null) "" else timeLabel(published, now)
                val importance = item.optInt("importance")
                val tube = when {
                    importance >= 80 -> R.drawable.tube_lit
                    importance >= 60 -> R.drawable.tube_warm
                    else -> R.drawable.tube_off
                }
                row.setImageViewResource(R.id.news_tube, tube)
                row.setTextViewText(R.id.news_source, item.optString("source"))
                row.setTextViewText(R.id.news_time, time)
                row.setTextViewText(R.id.news_summary, item.optString("summary").ifEmpty { item.optString("title") })
                row.setOnClickFillInIntent(R.id.item_root, Intent().setData(Uri.parse(item.optString("url"))))
                builder.addItem(item.optString("id").hashCode().toLong(), row)
            }
            views.setRemoteAdapter(R.id.widget_list_view, builder.build())
            views.setEmptyView(R.id.widget_list_view, R.id.empty_view)
            views.setPendingIntentTemplate(R.id.widget_list_view, PendingIntent.getActivity(
                context, widgetId, Intent(context, LinkActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE))

            views.setTextViewText(R.id.widget_updated, header(TgPrefs(context)))

            val open = PendingIntent.getActivity(context, 1, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            views.setOnClickPendingIntent(R.id.header_container, open)
            val refresh = PendingIntent.getActivity(context, 2,
                Intent(context, RefreshActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            views.setOnClickPendingIntent(R.id.refresh_btn, refresh)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
