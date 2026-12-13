package com.kagan.techglance.tech_glance

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import android.widget.RemoteViews
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class NewsWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) Work.enqueueSync(context)
    }

    companion object {
        const val ACTION_REFRESH = "com.kagan.techglance.WIDGET_REFRESH"
        private const val MAX_ITEMS = 20
        private val clock = DateTimeFormatter.ofPattern("HH:mm")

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
                val time = if (published == null) "" else DateUtils.getRelativeTimeSpanString(
                    published, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()
                val hot = if (item.optInt("importance") >= 80) "● " else ""
                row.setTextViewText(R.id.news_source, hot + item.optString("source"))
                row.setTextViewText(R.id.news_time, time)
                row.setTextViewText(R.id.news_summary, item.optString("summary").ifEmpty { item.optString("title") })
                row.setOnClickFillInIntent(R.id.item_root, Intent().setData(Uri.parse(item.optString("url"))))
                builder.addItem(item.optString("id").hashCode().toLong(), row)
            }
            views.setRemoteAdapter(R.id.widget_list_view, builder.build())
            views.setEmptyView(R.id.widget_list_view, R.id.empty_view)
            views.setPendingIntentTemplate(R.id.widget_list_view, PendingIntent.getActivity(
                context, widgetId, Intent(Intent.ACTION_VIEW),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE))

            val generated = store.latestGeneratedAt()
            val stamp = runCatching {
                clock.format(Instant.parse(generated).atZone(ZoneId.systemDefault()))
            }.getOrDefault("")
            views.setTextViewText(R.id.widget_updated, stamp)

            val open = PendingIntent.getActivity(context, 1, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            views.setOnClickPendingIntent(R.id.header_container, open)
            val refresh = PendingIntent.getBroadcast(context, 2,
                Intent(context, NewsWidgetProvider::class.java).setAction(ACTION_REFRESH),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            views.setOnClickPendingIntent(R.id.refresh_btn, refresh)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
