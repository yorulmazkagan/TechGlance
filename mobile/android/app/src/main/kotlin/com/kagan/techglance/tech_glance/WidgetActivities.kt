package com.kagan.techglance.tech_glance

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import kotlin.concurrent.thread

/**
 * Widget'taki yenile düğmesi. Görünmez bir ekran olarak açılır: MIUI, kapalı bir uygulamaya giden
 * yayınları (broadcast) engelleyebiliyor, ekran açılışını engellemiyor.
 */
class RefreshActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = applicationContext
        val prefs = TgPrefs(app)
        if (!prefs.configured) {
            Toast.makeText(app, "Önce TechGlance ayarlarını doldur", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        prefs.busyUntil = System.currentTimeMillis() + 60_000L
        NewsWidgetProvider.updateAll(app)
        Toast.makeText(app, "Yenileniyor…", Toast.LENGTH_SHORT).show()
        thread {
            val result = FeedSync.run(app)
            val message = when {
                result == "error" -> "Bağlantı yok, sonra yeniden denenecek"
                result == "updated" -> "Yeni haberler geldi"
                result != "not_modified" -> "Yenilenemedi ($result)"
                FeedSync.askServerIfOld(app) -> "Sunucu yeni haber topluyor, 1-2 dakika sürer"
                else -> "Zaten güncel"
            }
            if (result == "error") Work.enqueueSync(app)
            Handler(Looper.getMainLooper()).post { Toast.makeText(app, message, Toast.LENGTH_SHORT).show() }
        }
        finish()
    }
}

/** Widget'taki habere dokununca bağlantıyı açar. Android 14+ örtük ve değiştirilebilir PendingIntent'i reddeder. */
class LinkActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent?.data
        if (url != null) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) {
                Toast.makeText(this, "Bağlantı açılamadı", Toast.LENGTH_SHORT).show()
            }
        }
        finish()
    }
}
