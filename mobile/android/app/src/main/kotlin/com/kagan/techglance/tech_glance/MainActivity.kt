package com.kagan.techglance.tech_glance

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import org.json.JSONObject
import java.util.concurrent.Executors

private val READABLE = setOf("latest.json", "archive.json", "briefings.json", "results.json", "bookmarks.json",
    "votes.json", "taste.json", "weeklies.json")

class MainActivity : FlutterActivity() {
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var channel: MethodChannel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifier.ensureChannels(this)
        Ticker.schedule(this)
        Work.ensurePeriodic(this)
        Topics.sync(this)
        if (Build.VERSION.SDK_INT >= 33 && !Notifier.allowed(this)) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        val ch = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "techglance/native")
        ch.setMethodCallHandler { call, result -> handle(call, result) }
        channel = ch
        FeedSync.onUpdated = { channel?.invokeMethod("feedUpdated", null) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        channel?.invokeMethod("openTab", intent.getIntExtra(EXTRA_TAB, 0))
    }

    override fun onDestroy() {
        FeedSync.onUpdated = null
        channel = null
        io.shutdown()
        super.onDestroy()
    }

    private fun background(result: MethodChannel.Result, block: () -> Any?) {
        io.execute {
            try {
                val value = block()
                main.post { result.success(value) }
            } catch (e: Exception) {
                main.post { result.error("native", e.message ?: e.javaClass.simpleName, null) }
            }
        }
    }

    private fun handle(call: MethodCall, result: MethodChannel.Result) {
        val prefs = TgPrefs(this)
        val store = Store(this)
        when (call.method) {
            "read" -> {
                val name = call.argument<String>("name") ?: ""
                if (name !in READABLE) result.error("native", "bilinmeyen dosya: $name", null)
                else background(result) { store.read(name) }
            }
            "launchTab" -> result.success(intent?.getIntExtra(EXTRA_TAB, 0) ?: 0)
            "getConfig" -> result.success(prefs.toMap())
            "setConfig" -> {
                call.argument<String>("owner")?.let { prefs.owner = it }
                call.argument<String>("repo")?.let { prefs.repo = it }
                call.argument<String>("token")?.let { prefs.token = it }
                call.argument<String>("topic")?.let { prefs.topic = it }
                call.argument<String>("appRepo")?.let { prefs.appRepo = it }
                call.argument<Boolean>("breakingEnabled")?.let { prefs.breakingEnabled = it }
                Topics.sync(this)
                result.success(true)
            }
            "status" -> {
                val status = HashMap<String, Any>(prefs.statusMap())
                status["fcmAvailable"] = Topics.available(this)
                status["notificationsAllowed"] = Notifier.allowed(this)
                status["batteryUnrestricted"] = getSystemService(PowerManager::class.java)
                    .isIgnoringBatteryOptimizations(packageName)
                status["appVersion"] = packageManager.getPackageInfo(packageName, 0).versionName ?: ""
                result.success(status)
            }
            "sync" -> background(result) { FeedSync.run(this) }
            "request" -> {
                val id = Work.requestOnDemand(this,
                    call.argument<String>("kind") ?: "url",
                    call.argument<String>("url") ?: "",
                    call.argument<String>("itemId") ?: "")
                result.success(id)
            }
            "toggleBookmark" -> background(result) {
                store.toggleBookmark(JSONObject(call.argument<String>("item") ?: "{}"))
            }
            "vote" -> background(result) {
                store.vote(JSONObject(call.argument<String>("item") ?: "{}"), call.argument<Int>("value") ?: 0)
                NewsWidgetProvider.updateAll(this)
                true
            }
            "resetVotes" -> background(result) {
                store.resetVotes()
                NewsWidgetProvider.updateAll(this)
                true
            }
            "testConnection" -> background(result) {
                val r = GitHub(prefs).dataFile("feed/latest.json")
                when (r.code) {
                    200 -> "ok"
                    401 -> "Token geçersiz (401)"
                    403 -> "Token bu repoya erişemiyor (403)"
                    404 -> "Repo, data dalı veya latest.json bulunamadı (404)"
                    else -> "HTTP ${r.code}"
                }
            }
            "latestRelease" -> background(result) {
                GitHub(prefs).latestRelease(prefs.appRepo)?.let { rel ->
                    val assets = rel.optJSONArray("assets")
                    var apk = ""
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val a = assets.optJSONObject(i) ?: continue
                            if (a.optString("name").endsWith(".apk")) apk = a.optString("browser_download_url")
                        }
                    }
                    mapOf("tag" to rel.optString("tag_name"), "apk" to apk, "page" to rel.optString("html_url"))
                }
            }
            "share" -> {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, call.argument<String>("text") ?: "")
                startActivity(Intent.createChooser(send, null))
                result.success(true)
            }
            "openAutostart" -> {
                val miui = Intent().setComponent(ComponentName("com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity"))
                try {
                    startActivity(miui)
                } catch (e: Exception) {
                    openAppDetails()
                }
                result.success(true)
            }
            "openAppSettings" -> {
                openAppDetails()
                result.success(true)
            }
            "openNotificationSettings" -> {
                startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
                result.success(true)
            }
            else -> result.notImplemented()
        }
    }

    companion object {
        const val EXTRA_TAB = "tab"
    }

    private fun openAppDetails() {
        try {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }
}
