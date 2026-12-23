// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.radar

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jonjackson.xray.MainActivity
import com.jonjackson.xray.R

/** Quiet notifications: no sound, no buzz. Only shown if the user allowed notifications. */
object Alerts {
    private const val CHANNEL = "radar"

    /** True only when notifications can actually appear: the permission and the app's notification switch (any Android version). */
    fun allowed(ctx: Context) = (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
        NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    private fun channel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "App alerts", NotificationManager.IMPORTANCE_LOW).apply {
                description = "New apps checked, updates that add trackers, and watchlist score changes."
                setShowBadge(false)
            })
    }

    fun show(ctx: Context, id: Int, title: String, text: String, open: String? = null) {
        if (!allowed(ctx)) return
        channel(ctx)
        val intent = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .apply { open?.let { putExtra(MainActivity.EXTRA_OPEN, it) } }
        val pi = PendingIntent.getActivity(ctx, id, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, CHANNEL).setSmallIcon(R.drawable.ic_notify).setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text)).setContentIntent(pi).setAutoCancel(true).setSilent(true).build()
        runCatching { NotificationManagerCompat.from(ctx).notify(id, n) }
    }

    fun forChanges(ctx: Context, changes: List<Change>, newOn: Boolean, changesOn: Boolean) {
        changes.forEach { c ->
            val score = c.score?.let { " Score $it/100." } ?: ""
            when (c.kind) {
                Change.Kind.NEW -> if (newOn) show(ctx, c.pkg.hashCode(), "${c.label} checked", (
                    if (c.addedKits.isEmpty()) "No advertising or tracking kits found." else "Found ${c.addedKits.size} kit${if (c.addedKits.size == 1) "" else "s"}: ${c.addedKits.take(3).joinToString()}${if (c.addedKits.size > 3) "…" else ""}."
                    ) + score, c.pkg)
                Change.Kind.UPDATED -> if (changesOn) {
                    val parts = buildList {
                        if (c.addedKits.isNotEmpty()) add("added ${c.addedKits.size} kit${if (c.addedKits.size == 1) "" else "s"} (${c.addedKits.take(3).joinToString()})")
                        if (c.addedPerms.isNotEmpty()) add("now asks for ${c.addedPerms.take(3).joinToString().lowercase()}")
                    }
                    val what = if (parts.isEmpty()) "Its score went down" else "The update " + parts.joinToString(" and ")
                    show(ctx, c.pkg.hashCode(), "${c.label} changed", "$what.$score", c.pkg)
                }
            }
        }
    }
}
