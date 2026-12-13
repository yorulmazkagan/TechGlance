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
    var briefingEnabled: Boolean
        get() = p.getBoolean("briefing_enabled", true)
        set(v) = p.edit().putBoolean("briefing_enabled", v).apply()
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

    val lastSyncAt: Long get() = p.getLong("last_sync_at", 0)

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
        "briefingEnabled" to briefingEnabled,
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
}
