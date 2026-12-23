package com.kagan.techglance.tech_glance

import android.content.Context
import org.json.JSONObject

class TgPrefs(context: Context) {
    private val p = context.applicationContext.getSharedPreferences("tg_native", Context.MODE_PRIVATE)

    private fun str(key: String) = p.getString(key, "") ?: ""
    private fun put(key: String, value: String) = p.edit().putString(key, value).apply()

    var owner: String
        get() = str("owner")
        set(v) = put("owner", v.trim())
    var repo: String
        get() = str("repo").ifEmpty { "techglance-feed" }
        set(v) = put("repo", v.trim())
    var token: String
        get() = str("token")
        set(v) = put("token", v.trim())
    var topic: String
        get() = str("topic")
        set(v) = put("topic", v.trim())
    var subscribedTopic: String
        get() = str("subscribed_topic")
        set(v) = put("subscribed_topic", v)
    var appRepo: String
        get() = str("app_repo")
        set(v) = put("app_repo", v.trim())
    var breakingEnabled: Boolean
        get() = p.getBoolean("breaking_enabled", true)
        set(v) = p.edit().putBoolean("breaking_enabled", v).apply()
    var weeklyEtag: String
        get() = str("weekly_etag")
        set(v) = put("weekly_etag", v)
    var briefingEtag: String
        get() = str("briefing_etag")
        set(v) = put("briefing_etag", v)
    var latestEtag: String
        get() = str("latest_etag")
        set(v) = put("latest_etag", v)

    val configured: Boolean
        get() = owner.isNotEmpty() && repo.isNotEmpty() && token.isNotEmpty()

    fun recordSync(result: String) {
        p.edit().putLong("last_sync_at", System.currentTimeMillis()).putString("last_sync_result", result).apply()
    }

    fun recordPush(type: String) {
        p.edit().putLong("last_push_at", System.currentTimeMillis()).putString("last_push_type", type).apply()
    }

    fun recordUpdate() {
        p.edit().putLong("last_update_at", System.currentTimeMillis()).apply()
    }

    val lastSyncAt: Long get() = p.getLong("last_sync_at", 0L)
    val lastSyncResult: String get() = str("last_sync_result")

    /** Widget başlığında "yenileniyor" yazısının en geç ne zaman kalkacağı. */
    var busyUntil: Long
        get() = p.getLong("busy_until", 0L)
        set(v) = p.edit().putLong("busy_until", v).apply()

    /** Sunucu ne gönderirse göndersin, telefonda günde en çok [MAX_ALERTS] haber bildirimi gösterilir. */
    fun takeAlertSlot(today: String): Boolean = takeDaily("alerts", today, MAX_ALERTS)

    /** Widget'tan sunucuyu çalıştırma hakkı: saatte bir, günde en çok [MAX_SERVER_REFRESH]. */
    fun takeServerRefresh(today: String, now: Long): Boolean {
        if (now - p.getLong("server_refresh_at", 0L) < HOUR) return false
        if (!takeDaily("server_refresh", today, MAX_SERVER_REFRESH)) return false
        p.edit().putLong("server_refresh_at", now).apply()
        return true
    }

    private fun takeDaily(key: String, today: String, max: Int): Boolean = synchronized(LOCK) {
        val used = if (str("${key}_day") == today) p.getInt("${key}_count", 0) else 0
        if (used >= max) return false
        p.edit().putString("${key}_day", today).putInt("${key}_count", used + 1).commit()
        true
    }

    fun pending(): JSONObject = runCatching { JSONObject(str("pending")) }.getOrDefault(JSONObject())

    fun addPending(requestId: String, url: String, itemId: String) {
        val all = pending()
        all.put(requestId, JSONObject().put("url", url).put("item_id", itemId).put("ts", System.currentTimeMillis()))
        val cutoff = System.currentTimeMillis() - 24 * 3600 * 1000L
        all.keys().asSequence().toList().forEach { key ->
            if ((all.optJSONObject(key)?.optLong("ts", 0L) ?: 0L) < cutoff) all.remove(key)
        }
        put("pending", all.toString())
    }

    fun takePending(requestId: String): JSONObject? {
        val all = pending()
        val entry = all.optJSONObject(requestId) ?: return null
        all.remove(requestId)
        put("pending", all.toString())
        return entry
    }

    fun toMap(): Map<String, Any> = mapOf(
        "owner" to owner,
        "repo" to repo,
        "token" to token,
        "topic" to topic,
        "appRepo" to appRepo,
        "breakingEnabled" to breakingEnabled,
    )

    fun statusMap(): Map<String, Any> = mapOf(
        "lastSyncAt" to p.getLong("last_sync_at", 0),
        "lastSyncResult" to str("last_sync_result"),
        "lastUpdateAt" to p.getLong("last_update_at", 0),
        "lastPushAt" to p.getLong("last_push_at", 0),
        "lastPushType" to str("last_push_type"),
        "subscribedTopic" to subscribedTopic,
        "pendingRequests" to pending().length(),
    )

    companion object {
        const val HOUR = 3600 * 1000L
        private const val MAX_ALERTS = 2
        private const val MAX_SERVER_REFRESH = 5
        private val LOCK = Any()
    }
}
