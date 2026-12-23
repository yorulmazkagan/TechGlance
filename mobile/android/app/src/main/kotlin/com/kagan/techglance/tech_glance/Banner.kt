package com.kagan.techglance.tech_glance

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

/** Bildirim genişletilince görünen neon afiş. Başlık ve açıklama her zaman tamamı sığacak boyutta çizilir. */
object Banner {
    private const val W = 1200
    private const val H = 600
    private const val LEFT = 104f
    private const val TEXT_WIDTH = 740
    private val NEON = Color.rgb(177, 76, 255)
    private val CORE = Color.rgb(240, 214, 255)

    fun draw(context: Context, title: String, body: String): Bitmap {
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.BLACK)
        val glow = Paint(Paint.ANTI_ALIAS_FLAG)
        glow.shader = RadialGradient(1010f, 300f, 460f, Color.argb(120, 96, 24, 170), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), glow)

        BitmapFactory.decodeResource(context.resources, R.drawable.banner_logo)?.let {
            canvas.drawBitmap(it, null, android.graphics.Rect(884, 183, 1180, 417), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val tube = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NEON; maskFilter = BlurMaskFilter(26f, BlurMaskFilter.Blur.NORMAL) }
        canvas.drawRoundRect(46f, 70f, 62f, 530f, 8f, 8f, tube)
        canvas.drawRoundRect(49f, 70f, 59f, 530f, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CORE })

        var scale = 1f
        var heading = layout(title, 74f, font(context, R.font.space_grotesk_bold), Color.WHITE)
        var text = layout(body, 44f, Typeface.DEFAULT, Color.rgb(205, 192, 226))
        while (heading.height + text.height + 28 > H - 110 && scale > 0.5f) {
            scale -= 0.06f
            heading = layout(title, 74f * scale, font(context, R.font.space_grotesk_bold), Color.WHITE)
            text = layout(body, 44f * scale, Typeface.DEFAULT, Color.rgb(205, 192, 226))
        }
        canvas.translate(LEFT, (H - heading.height - text.height - 28) / 2f)
        heading.draw(canvas)
        canvas.translate(0f, heading.height + 28f)
        text.draw(canvas)
        return bitmap
    }

    private fun font(context: Context, id: Int): Typeface =
        runCatching { context.resources.getFont(id) }.getOrDefault(Typeface.DEFAULT_BOLD)

    private fun layout(value: String, size: Float, face: Typeface, ink: Int): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = face; color = ink }
        return StaticLayout.Builder.obtain(value, 0, value.length, paint, TEXT_WIDTH)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.06f)
            .build()
    }
}
