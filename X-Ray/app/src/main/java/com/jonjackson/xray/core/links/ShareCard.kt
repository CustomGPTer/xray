// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.links

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.jonjackson.xray.core.score.PrivacyScoring
import java.io.File

/** A picture of an app's X-ray to send to someone. Made on the phone; sent only where the user chooses. */
object ShareCard {
    data class Data(val name: String, val pkg: String, val icon: Bitmap?, val score: Int, val ads: Int, val trackers: Int, val highPerms: Int, val note: String)

    private fun col(s: Int) = when { s >= 90 -> 0xFF34D399.toInt(); s >= 70 -> 0xFF2EE6C5.toInt(); s >= 50 -> 0xFFFFB547.toInt(); else -> 0xFFFF5D73.toInt() }

    fun render(d: Data): Bitmap {
        val w = 1080; val h = 1350
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(0xFF070B16.toInt())
        p.shader = RadialGradient(200f, 120f, 900f, 0x402EE6C5, 0x002EE6C5, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = RadialGradient(1000f, 1200f, 800f, 0x388B7CFF, 0x008B7CFF, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p); p.shader = null
        p.color = 0x10FFFFFF; var x = 0f; while (x < w) { c.drawLine(x, 0f, x, h.toFloat(), p); x += 60f }; var y = 0f; while (y < h) { c.drawLine(0f, y, w.toFloat(), y, p); y += 60f }
        // icon
        d.icon?.let { c.drawBitmap(it, null, RectF(w / 2f - 110, 110f, w / 2f + 110, 330f), Paint(Paint.FILTER_BITMAP_FLAG)) }
        val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        // Measured to fit the picture with a margin: wide names shrink a little, then shorten with an ellipsis.
        val room = w - 120f
        t.textSize = 64f; if (t.measureText(d.name) > room) t.textSize = maxOf(44f, 64f * room / t.measureText(d.name))
        c.drawText(fitText(d.name, t, room), w / 2f, 420f, t)
        t.typeface = Typeface.MONOSPACE; t.textSize = 30f; t.color = 0xFF9AA4BD.toInt(); c.drawText(fitText(d.pkg, t, room), w / 2f, 470f, t)
        // gauge
        val sc = col(d.score)
        val r = RectF(w / 2f - 210, 540f, w / 2f + 210, 960f)
        val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 34f; strokeCap = Paint.Cap.ROUND; color = 0xFF1F2942.toInt() }
        c.drawArc(r, 135f, 270f, false, arc)
        arc.color = sc; arc.alpha = 70; arc.strokeWidth = 70f; c.drawArc(r, 135f, 270f * d.score / 100f, false, arc)
        arc.alpha = 255; arc.strokeWidth = 34f; c.drawArc(r, 135f, 270f * d.score / 100f, false, arc)
        t.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); t.color = sc; t.textSize = 150f; c.drawText("${d.score}", w / 2f, 790f, t)
        t.textSize = 36f; t.color = 0xFF9AA4BD.toInt(); t.typeface = Typeface.DEFAULT; c.drawText("/ 100", w / 2f, 845f, t)
        t.textSize = 56f; t.color = sc; t.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); c.drawText(PrivacyScoring.grade(d.score), w / 2f, 1030f, t)
        // stats
        val stats = listOf(Triple("${d.ads}", "ad kits", 0xFFFF5D73.toInt()), Triple("${d.trackers}", "trackers", 0xFFFFB547.toInt()), Triple("${d.highPerms}", "high-risk\npermissions", 0xFF8B7CFF.toInt()))
        stats.forEachIndexed { i, (v, l, k) ->
            val cx = w / 2f + (i - 1) * 300f
            val box = RectF(cx - 130, 1080f, cx + 130, 1230f)
            p.color = k; p.alpha = 34; c.drawRoundRect(box, 32f, 32f, p); p.alpha = 255
            t.color = k; t.textSize = 64f; c.drawText(v, cx, 1158f, t)
            t.color = 0xFF9AA4BD.toInt(); t.textSize = 26f; t.typeface = Typeface.DEFAULT
            l.split('\n').forEachIndexed { j, line -> c.drawText(line, cx, 1196f + j * 28f, t) }
            t.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        t.textSize = 28f; t.color = 0xFF2EE6C5.toInt(); t.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        c.drawText("Checked with X-Ray  ·  torusapps.com/xray", w / 2f, 1300f, t)
        return b
    }

    private fun fitText(s: String, p: Paint, width: Float): String =
        if (p.measureText(s) <= width) s else android.text.TextUtils.ellipsize(s, android.text.TextPaint(p), width, android.text.TextUtils.TruncateAt.END).toString()

    /**
     * Draws and saves the picture off the main thread, then opens the share sheet. Each share gets its own
     * file, and earlier ones are only tidied once they're an hour old, so an app still reading one isn't cut off.
     * Returns an error message, or null when the share sheet opened.
     */
    suspend fun share(ctx: Context, d: Data): String? {
        val f = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
                dir.listFiles()?.forEach { if (System.currentTimeMillis() - it.lastModified() > 3_600_000L) it.delete() }
                val f = File(dir, "${d.name.replace(Regex("[^A-Za-z0-9 ]"), "").trim().ifBlank { "app" }} X-Ray ${System.currentTimeMillis().toString(36)}.png")
                val bmp = render(d)
                val ok = try { f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } } finally { bmp.recycle() }
                if (!ok || f.length() == 0L) { f.delete(); null } else f
            }.getOrNull()
        } ?: return "Couldn't make the picture. Your phone may be short of space."
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.handoff", f)
        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, "${d.name} scores ${d.score}/100 for privacy on X-Ray. ${d.note}").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return runCatching { ctx.startActivity(Intent.createChooser(send, "Share ${d.name}'s X-ray").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); null }.getOrElse { "Nothing on this phone can share pictures." }
    }

    @Suppress("unused") private fun unused(r: Rect, s: LinearGradient) = Unit
}
