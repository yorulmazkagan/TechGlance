package com.kagan.techglance.tech_glance

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class GitHub(private val prefs: TgPrefs) {
    data class Response(val code: Int, val body: String?, val etag: String?)

    private fun open(url: String): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 20_000
        c.setRequestProperty("User-Agent", "TechGlance-Android")
        c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        if (prefs.token.isNotEmpty()) c.setRequestProperty("Authorization", "Bearer ${prefs.token}")
        return c
    }

    fun dataFile(path: String, etag: String? = null): Response {
        val c = open("https://api.github.com/repos/${prefs.owner}/${prefs.repo}/contents/$path?ref=data")
        c.setRequestProperty("Accept", "application/vnd.github.raw+json")
        if (!etag.isNullOrEmpty()) c.setRequestProperty("If-None-Match", etag)
        try {
            val code = c.responseCode
            val body = if (code == 200) c.inputStream.bufferedReader().use { it.readText() } else null
            return Response(code, body, c.getHeaderField("ETag"))
        } finally {
            c.disconnect()
        }
    }

    fun dispatch(inputs: Map<String, String>): Int {
        val c = open("https://api.github.com/repos/${prefs.owner}/${prefs.repo}/actions/workflows/run.yml/dispatches")
        c.requestMethod = "POST"
        c.doOutput = true
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.setRequestProperty("Content-Type", "application/json")
        val body = JSONObject().put("ref", "main").put("inputs", JSONObject(inputs)).toString()
        try {
            c.outputStream.use { it.write(body.toByteArray()) }
            return c.responseCode
        } finally {
            c.disconnect()
        }
    }

    fun latestRelease(appRepo: String): JSONObject? {
        if (!appRepo.contains("/")) return null
        val c = URL("https://api.github.com/repos/$appRepo/releases/latest").openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 20_000
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.setRequestProperty("User-Agent", "TechGlance-Android")
        try {
            if (c.responseCode != 200) return null
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally {
            c.disconnect()
        }
    }
}
