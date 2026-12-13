package com.kagan.techglance.tech_glance

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast

class ShareActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = if (intent?.action == Intent.ACTION_SEND) intent.getStringExtra(Intent.EXTRA_TEXT) ?: "" else ""
        val url = Regex("https?://\\S+").find(text)?.value?.trimEnd(')', '.', ',', '"', '\'')
        val message = when {
            url == null -> "Paylaşılan metinde bağlantı yok"
            !TgPrefs(this).configured -> "Önce TechGlance ayarlarını doldur"
            else -> {
                Work.requestOnDemand(this, "url", url, "")
                "Özet istendi, yaklaşık 1 dakika içinde bildirim gelir"
            }
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        finish()
    }
}
