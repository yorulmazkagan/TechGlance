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

    fun writeLatest(text: String) = synchronized(LOCK) {
        write("latest.json", text)
        rebuildTaste()
    }

    fun latestItems(): List<JSONObject> {
        val root = runCatching { JSONObject(read("latest.json") ?: return emptyList()) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("items") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }

    fun latestGeneratedAt(): String =
        runCatching { JSONObject(read("latest.json") ?: "{}").optString("generated_at") }.getOrDefault("")

    fun mergeArchive(items: List<JSONObject>, retentionDays: Long = 30) = synchronized(LOCK) {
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

    fun saveBriefing(entry: JSONObject) = synchronized(LOCK) {
        val all = readArray("briefings.json")
        val key = entry.optString("date") + entry.optString("slot")
        val out = JSONArray().put(entry)
        for (i in 0 until all.length()) {
            val old = all.optJSONObject(i) ?: continue
            if (old.optString("date") + old.optString("slot") != key && out.length() < 30) out.put(old)
        }
        write("briefings.json", out.toString())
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

    fun saveWeekly(entry: JSONObject) = synchronized(LOCK) {
        val all = readArray("weeklies.json")
        val out = JSONArray().put(entry)
        for (i in 0 until all.length()) {
            val old = all.optJSONObject(i) ?: continue
            if (old.optString("to") != entry.optString("to") && out.length() < 12) out.put(old)
        }
        write("weeklies.json", out.toString())
    }

    private fun readObject(name: String): JSONObject =
        runCatching { JSONObject(read(name) ?: "{}") }.getOrDefault(JSONObject())

    private fun featuresOf(o: JSONObject): List<String> {
        val tags = o.optJSONArray("tags")
        val list = if (tags == null) emptyList() else (0 until tags.length()).map { tags.optString(it) }
        return Taste.features(list.filter { it.isNotBlank() }, o.optString("category"), o.optString("source"))
    }

    /** value: 1 beğendi, -1 beğenmedi, 0 oyu geri aldı. */
    fun vote(item: JSONObject, value: Int) = synchronized(LOCK) {
        val votes = readObject("votes.json")
        val id = item.optString("id")
        votes.remove(id)
        if (value != 0) {
            votes.put(id, JSONObject().put("v", value).put("tags", item.optJSONArray("tags") ?: JSONArray())
                .put("category", item.optString("category")).put("source", item.optString("source"))
                .put("ts", System.currentTimeMillis()))
        }
        val ids = votes.keys().asSequence().toList()
        if (ids.size > MAX_VOTES) {
            ids.sortedBy { votes.optJSONObject(it)?.optLong("ts", 0L) ?: 0L }.take(ids.size - MAX_VOTES)
                .forEach { votes.remove(it) }
        }
        write("votes.json", votes.toString())
        rebuildTaste()
    }

    fun resetVotes() = synchronized(LOCK) {
        write("votes.json", "{}")
        rebuildTaste()
    }

    /** Uygulama ve widget aynı ek puanı bu dosyadan okur. */
    private fun rebuildTaste() {
        val votes = readObject("votes.json")
        val parsed = votes.keys().asSequence().mapNotNull { votes.optJSONObject(it) }
            .map { Taste.Vote(it.optInt("v", 0), featuresOf(it)) }.toList()
        val weights = Taste.weights(parsed)
        val out = JSONObject()
        for (item in latestItems()) {
            val id = item.optString("id")
            val bonus = if (votes.optJSONObject(id)?.optInt("v", 0) == -1) Taste.DISLIKED
                else Taste.bonus(featuresOf(item), weights)
            if (bonus != 0.0) out.put(id, Math.round(bonus * 10) / 10.0)
        }
        write("taste.json", out.toString())
    }

    fun saveResult(result: JSONObject) = synchronized(LOCK) {
        val all = readArray("results.json")
        val out = JSONArray().put(result)
        for (i in 0 until all.length()) {
            val old = all.optJSONObject(i) ?: continue
            if (old.optString("request_id") != result.optString("request_id") && out.length() < 100) out.put(old)
        }
        write("results.json", out.toString())
    }

    fun toggleBookmark(item: JSONObject): Boolean = synchronized(LOCK) {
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
        added
    }

    /** Uygulamadaki "Önemli" sıralamasıyla aynı: puan, haber eskidikçe düşer. */
    fun widgetItems(limit: Int): List<JSONObject> {
        val now = System.currentTimeMillis()
        val taste = readObject("taste.json")
        return latestItems()
            .sortedByDescending { rank(it, now) + taste.optDouble(it.optString("id"), 0.0) }
            .take(limit)
    }

    companion object {
        private val LOCK = Any()
        private const val DECAY_PER_HOUR = 1.5
        private const val MAX_VOTES = 1000

        fun rank(item: JSONObject, now: Long): Double {
            val published = publishedMillis(item) ?: now
            return score(item) - DECAY_PER_HOUR * maxOf(0L, now - published) / 3_600_000.0
        }

        fun publishedMillis(item: JSONObject): Long? =
            item.optString("published_at").takeIf { it.isNotEmpty() && it != "null" }
                ?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }

        fun score(item: JSONObject): Double =
            0.4 * item.optInt("relevance", 0) + 0.6 * item.optInt("importance", 0)

        fun today(): String = LocalDate.now(ZoneId.systemDefault()).toString()
    }
}
