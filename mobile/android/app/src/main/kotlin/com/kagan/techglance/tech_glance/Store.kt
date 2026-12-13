package com.kagan.techglance.tech_glance

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class Store(context: Context) {
    private val dir = File(context.applicationContext.filesDir, "feed").apply { mkdirs() }

    private fun file(name: String) = File(dir, name)

    fun read(name: String): String? = file(name).takeIf { it.exists() }?.readText()

    private fun write(name: String, text: String) {
        val tmp = file("$name.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(file(name))) {
            file(name).writeText(text)
            tmp.delete()
        }
    }

    private fun readArray(name: String): JSONArray =
        runCatching { JSONArray(read(name) ?: "[]") }.getOrDefault(JSONArray())

    fun hasLatest() = file("latest.json").exists()

    fun writeLatest(text: String) = write("latest.json", text)

    fun latestItems(): List<JSONObject> {
        val root = runCatching { JSONObject(read("latest.json") ?: return emptyList()) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("items") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }

    fun latestGeneratedAt(): String =
        runCatching { JSONObject(read("latest.json") ?: "{}").optString("generated_at") }.getOrDefault("")

    fun mergeArchive(items: List<JSONObject>, retentionDays: Long = 30) {
        val archive = runCatching { JSONObject(read("archive.json") ?: "{}") }.getOrDefault(JSONObject())
        val now = System.currentTimeMillis()
        for (item in items) {
            val id = item.optString("id")
            if (id.isEmpty()) continue
            val previous = archive.optJSONObject(id)
            item.put("_added", previous?.optLong("_added", now) ?: now)
            archive.put(id, item)
        }
        val cutoff = now - retentionDays * 24 * 3600 * 1000L
        archive.keys().asSequence().toList().forEach { key ->
            val entry = archive.optJSONObject(key)
            val time = entry?.let { publishedMillis(it) ?: it.optLong("_added", 0L) } ?: 0L
            if (time < cutoff) archive.remove(key)
        }
        write("archive.json", archive.toString())
    }

    fun saveBriefing(entry: JSONObject) {
        val all = readArray("briefings.json")
        val key = entry.optString("date") + entry.optString("slot")
        val out = JSONArray().put(entry)
        for (i in 0 until all.length()) {
            val old = all.optJSONObject(i) ?: continue
            if (old.optString("date") + old.optString("slot") != key && out.length() < 30) out.put(old)
        }
        write("briefings.json", out.toString())
    }

    fun hasBriefing(date: String, slot: String): Boolean {
        val all = readArray("briefings.json")
        return (0 until all.length()).any {
            val e = all.optJSONObject(it)
            e != null && e.optString("date") == date && e.optString("slot") == slot
        }
    }

    fun briefingFromPush(data: Map<String, String>): JSONObject {
        val items = JSONArray()
        val compact = runCatching { JSONArray(data["items"] ?: "[]") }.getOrDefault(JSONArray())
        for (i in 0 until compact.length()) {
            val c = compact.optJSONObject(i) ?: continue
            items.put(JSONObject()
                .put("id", c.optString("id"))
                .put("title", c.optString("t"))
                .put("what", c.optString("s"))
                .put("why", c.optString("y"))
                .put("url", c.optString("u")))
        }
        return JSONObject()
            .put("slot", data["slot"] ?: "")
            .put("date", data["date"] ?: "")
            .put("fallback", data["fallback"] == "1")
            .put("received_at", System.currentTimeMillis())
            .put("items", items)
    }

    fun saveResult(result: JSONObject) {
        val all = readArray("results.json")
        val out = JSONArray().put(result)
        for (i in 0 until all.length()) {
            val old = all.optJSONObject(i) ?: continue
            if (old.optString("request_id") != result.optString("request_id") && out.length() < 100) out.put(old)
        }
        write("results.json", out.toString())
    }

    fun toggleBookmark(item: JSONObject): Boolean {
        val all = runCatching { JSONObject(read("bookmarks.json") ?: "{}") }.getOrDefault(JSONObject())
        val id = item.optString("id")
        val added = if (all.has(id)) {
            all.remove(id)
            false
        } else {
            item.put("_saved", System.currentTimeMillis())
            all.put(id, item)
            true
        }
        write("bookmarks.json", all.toString())
        return added
    }

    fun widgetItems(limit: Int): List<JSONObject> {
        val items = latestItems()
        val dayAgo = System.currentTimeMillis() - 24 * 3600 * 1000L
        val (recent, older) = items.partition { (publishedMillis(it) ?: 0L) >= dayAgo }
        val ranked = recent.sortedByDescending { score(it) } + older.sortedByDescending { publishedMillis(it) ?: 0L }
        return ranked.take(limit)
    }

    companion object {
        fun publishedMillis(item: JSONObject): Long? =
            item.optString("published_at").takeIf { it.isNotEmpty() && it != "null" }
                ?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }

        fun score(item: JSONObject): Double =
            0.6 * item.optInt("relevance", 0) + 0.4 * item.optInt("importance", 0)

        fun today(): String = LocalDate.now(ZoneId.systemDefault()).toString()
    }
}
