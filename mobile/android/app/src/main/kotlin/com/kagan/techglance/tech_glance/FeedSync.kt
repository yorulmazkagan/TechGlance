package com.kagan.techglance.tech_glance

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.IOException

object FeedSync {
    @Volatile
    var onUpdated: (() -> Unit)? = null

    private val lock = Any()

    fun run(context: Context): String = synchronized(lock) {
        val prefs = TgPrefs(context)
        if (!prefs.configured) return "not_configured"
        val store = Store(context)
        val response = try {
            GitHub(prefs).dataFile("feed/latest.json", if (store.hasLatest()) prefs.latestEtag else null)
        } catch (e: IOException) {
            prefs.recordSync("error: ${e.javaClass.simpleName}")
            return "error"
        }
        when (response.code) {
            304 -> {
                prefs.recordSync("not_modified")
                "not_modified"
            }
            200 -> {
                val body = response.body ?: return "error"
                val root = runCatching { JSONObject(body) }.getOrNull()
                if (root == null || root.optInt("v") != 2) {
                    prefs.recordSync("bad_json")
                    return "bad_json"
                }
                store.writeLatest(body)
                val arr = root.optJSONArray("items")
                val items = if (arr == null) emptyList() else (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
                store.mergeArchive(items)
                prefs.latestEtag = response.etag ?: ""
                prefs.recordSync("updated")
                prefs.recordUpdate()
                NewsWidgetProvider.updateAll(context)
                onUpdated?.let { cb -> Handler(Looper.getMainLooper()).post { cb() } }
                "updated"
            }
            else -> {
                prefs.recordSync("http ${response.code}")
                "http_${response.code}"
            }
        }
    }

    fun fetchBriefing(context: Context, date: String, slot: String): Boolean {
        val prefs = TgPrefs(context)
        if (!prefs.configured) return false
        val store = Store(context)
        if (store.hasBriefing(date, slot)) return true
        val response = GitHub(prefs).dataFile("feed/briefing.json")
        if (response.code != 200 || response.body == null) return false
        val root = runCatching { JSONObject(response.body) }.getOrNull() ?: return false
        if (root.optString("date") != date || root.optString("slot") != slot) return false
        root.put("received_at", System.currentTimeMillis())
        store.saveBriefing(root)
        if (prefs.briefingEnabled) Notifier.briefing(context, root)
        return true
    }

    fun fetchResult(context: Context, requestId: String): Boolean {
        val prefs = TgPrefs(context)
        val response = GitHub(prefs).dataFile("feed/ondemand/$requestId.json")
        if (response.code != 200 || response.body == null) return false
        val result = runCatching { JSONObject(response.body) }.getOrNull() ?: return false
        val pending = prefs.takePending(requestId)
        result.put("item_id", pending?.optString("item_id") ?: "")
        result.put("received_at", System.currentTimeMillis())
        Store(context).saveResult(result)
        Notifier.result(context, result)
        onUpdated?.let { cb -> Handler(Looper.getMainLooper()).post { cb() } }
        return true
    }
}
