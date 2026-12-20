// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.widget.RemoteViews
import com.jonjackson.xray.MainActivity
import com.jonjackson.xray.R
import com.jonjackson.xray.XrayApp
import com.jonjackson.xray.core.score.PrivacyScoring
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/** Home-screen widget: the phone's privacy score at a glance. Tapping it opens X-Ray. */
class ScoreWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = draw(ctx, mgr, ids)

    companion object {
        private fun prefs(ctx: Context) = ctx.getSharedPreferences("widget", Context.MODE_PRIVATE)

        /** Called whenever the phone score changes. */
        fun save(ctx: Context, score: Int?, scored: Int) {
            val p = prefs(ctx)
            if (p.getInt("score", -2) == (score ?: -1) && p.getInt("scored", -1) == scored) return
            p.edit().putInt("score", score ?: -1).putInt("scored", scored).apply()
            redraw(ctx)
        }

        fun redraw(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, ScoreWidget::class.java))
            if (ids.isNotEmpty()) draw(ctx, mgr, ids)
        }

        /** Works the score out again from what's already been checked (used by the background radar). */
        suspend fun refreshFromCache(app: XrayApp) {
            val apps = app.apps.loadInstalled().filter { !it.isSystem }
            val scores = apps.mapNotNull { app.scanner.cachedFull(it.packageName, it.lastUpdate)?.score }
            save(app, if (scores.isEmpty()) null else scores.average().toInt(), scores.size)
        }

        private fun draw(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
            val p = prefs(ctx)
            val score = p.getInt("score", -1).takeIf { it >= 0 }
            val scored = p.getInt("scored", 0)
            val v = RemoteViews(ctx.packageName, R.layout.widget_score)
            v.setImageViewBitmap(R.id.gauge, gauge(score))
            v.setTextViewText(R.id.grade, score?.let { PrivacyScoring.grade(it) } ?: "Open X-Ray")
            v.setTextColor(R.id.grade, colour(score))
            v.setTextViewText(R.id.sub, if (score == null) "to check your apps" else "$scored apps checked")
            val pi = PendingIntent.getActivity(ctx, 7, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
            v.setOnClickPendingIntent(R.id.root, pi)
            ids.forEach { mgr.updateAppWidget(it, v) }
        }

        private fun colour(s: Int?) = when {
            s == null -> Color.parseColor("#2EE6C5"); s >= 90 -> Color.parseColor("#34D399"); s >= 70 -> Color.parseColor("#2EE6C5")
            s >= 50 -> Color.parseColor("#FFB547"); else -> Color.parseColor("#FF5D73")
        }

        private fun gauge(score: Int?): Bitmap {
            val size = 220
            val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            val sw = 20f
            val r = RectF(sw, sw, size - sw, size - sw)
            val col = colour(score)
            c.drawArc(r, 135f, 270f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = sw; strokeCap = Paint.Cap.ROUND; color = Color.parseColor("#1F2942") })
            if (score != null) {
                val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = sw * 2f; strokeCap = Paint.Cap.ROUND; color = col; alpha = 60 }
                c.drawArc(r, 135f, 270f * score / 100f, false, glow)
                val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = sw; strokeCap = Paint.Cap.ROUND; color = col }
                c.drawArc(r, 135f, 270f * score / 100f, false, arc)
            }
            val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col; textSize = 74f; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
            c.drawText(score?.toString() ?: "··", size / 2f, size / 2f + 24f, t)
            val s = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#9AA4BD"); textSize = 24f; textAlign = Paint.Align.CENTER }
            c.drawText("/ 100", size / 2f, size / 2f + 62f, s)
            return b
        }
    }
}
