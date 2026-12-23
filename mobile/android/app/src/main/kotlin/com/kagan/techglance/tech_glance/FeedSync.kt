package com.kagan.techglance.tech_glance

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.IOException
import java.time.Instant

object FeedSync {
    @Volatile
    var onUpdated: (() -> Unit)? = null

    private val lock = Any()

    /** Her sonuçta widget'ı da yeniler; böylece widget ile uygulama hep aynı dosyayı gösterir. */
    fun run(context: Context): String = synchronized(lock) {
        val prefs = TgPrefs(context)
        if (!prefs.configured) return "not_configured"
        val result = try {
            fetchLatest(context, prefs)
        } catch (e: IOException) {
            "error"
        }
        if (result == "updated" || result == "not_modified") {
            runCatching { syncBriefing(context, prefs) }
            runCatching { syncWeekly(context, prefs) }
        }
        prefs.recordSync(result)
        prefs.busyUntil = 0L
        NewsWidgetProvider.updateAll(context)
        if (result == "updated") notifyApp()
        result
    }

    private fun fetchLatest(context: Context, prefs: TgPrefs): String {
        val store = Store(context)
        val response = GitHub(prefs).dataFile("feed/latest.json", if (store.hasLatest()) prefs.latestEtag else null)
        if (response.code == 304) return "not_modified"
        if (response.code != 200) return "http_${response.code}"
        val body = response.body ?: return "bad_json"
        val root = runCatching { JSONObject(body) }.getOrNull()
        if (root == null || root.optInt("v") != 2) return "bad_json"
        store.writeLatest(body)
        val arr = root.optJSONArray("items")
        store.mergeArchive(if (arr == null) emptyList() else (0 until arr.length()).mapNotNull { arr.optJSONObject(it) })
        prefs.latestEtag = response.etag ?: ""
        prefs.recordUpdate()
        return "updated"
    }

    /** Brifing push'u kaçarsa buradan tamamlanır. */
    private fun syncBriefing(context: Context, prefs: TgPrefs) {
        val response = GitHub(prefs).dataFile("feed/briefing.json", prefs.briefingEtag)
        if (response.code != 200 || response.body == null) return
        val root = runCatching { JSONObject(response.body) }.getOrNull() ?: return
        root.put("received_at", System.currentTimeMillis())
        Store(context).saveBriefing(root)
        prefs.briefingEtag = response.etag ?: ""
        notifyApp()
    }

    private fun syncWeekly(context: Context, prefs: TgPrefs) {
        val response = GitHub(prefs).dataFile("feed/weekly.json", prefs.weeklyEtag)
        if (response.code != 200 || response.body == null) return
        val root = runCatching { JSONObject(response.body) }.getOrNull() ?: return
        Store(context).saveWeekly(root)
        prefs.weeklyEtag = response.etag ?: ""
        notifyApp()
    }

    /** Sunucudaki veri bir saatten eskiyse sunucuyu da çalıştırır. Çalıştırdıysa true döner. */
    fun askServerIfOld(context: Context): Boolean {
        val prefs = TgPrefs(context)
        val now = System.currentTimeMillis()
        val generated = runCatching { Instant.parse(Store(context).latestGeneratedAt()).toEpochMilli() }.getOrDefault(0L)
        if (now - generated < TgPrefs.HOUR || !prefs.takeServerRefresh(Store.today(), now)) return false
        val code = try {
            GitHub(prefs).dispatch(mapOf("mode" to "on_demand", "kind" to "refresh"))
        } catch (e: IOException) {
            return false
        }
        if (code !in 200..299) return false
        prefs.busyUntil = now + 4 * 60 * 1000L
        NewsWidgetProvider.updateAll(context)
        Work.enqueueSync(context, delaySeconds = 150)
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
        notifyApp()
        return true
    }

    fun notifyApp() {
        onUpdated?.let { cb -> Handler(Looper.getMainLooper()).post { cb() } }
    }
}
