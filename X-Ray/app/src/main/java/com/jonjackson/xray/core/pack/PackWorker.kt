// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.pack

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.jonjackson.xray.XrayApp
import com.jonjackson.xray.data.UpdateMode
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

/** Fetches the daily pack in the background, only on the connection the user allowed. */
class PackWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as XrayApp
        app.pack.ready.await()
        val updated = app.pack.update()
        if (updated) runCatching { watchAlerts(app) }
        return if (updated || app.pack.status.value.error == null) Result.success() else Result.retry()
    }

    /** Tells you, quietly, when an app on your watchlist scores differently in today's pack. */
    private suspend fun watchAlerts(app: XrayApp) {
        val s = app.settings.flow.first()
        val prefs = app.getSharedPreferences("watchscores", Context.MODE_PRIVATE)
        val ed = prefs.edit()
        for (pkg in s.watch) {
            val e = app.catalogue.entry(pkg) ?: continue
            val now = e.score ?: continue
            val before = prefs.getInt(pkg, -1)
            if (before >= 0 && before != now && s.notifyWatch)
                com.jonjackson.xray.core.radar.Alerts.show(app, ("w" + pkg).hashCode(), "${e.name}: score ${if (now < before) "down" else "up"} to $now",
                    "It was $before. Open X-Ray to see what changed.", null)
            ed.putInt(pkg, now)
        }
        ed.apply()
    }

    companion object {
        private const val DAILY = "xray-pack-daily"
        private const val NOW = "xray-pack-now"

        fun schedule(ctx: Context, mode: UpdateMode, offline: Boolean) {
            val wm = WorkManager.getInstance(ctx)
            if (offline || mode == UpdateMode.MANUAL) { wm.cancelUniqueWork(DAILY); return }
            val c = Constraints.Builder()
                .setRequiredNetworkType(if (mode == UpdateMode.WIFI) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true).build()
            wm.enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<PackWorker>(24, TimeUnit.HOURS, 4, TimeUnit.HOURS).setConstraints(c).build())
        }

        /** First run, or "Update now": as soon as there's a connection the user allows. */
        fun once(ctx: Context, anyNetwork: Boolean) {
            val c = Constraints.Builder().setRequiredNetworkType(if (anyNetwork) NetworkType.CONNECTED else NetworkType.UNMETERED).build()
            WorkManager.getInstance(ctx).enqueueUniqueWork(NOW, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<PackWorker>().setConstraints(c).build())
        }
    }
}
