// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.radar

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.jonjackson.xray.XrayApp
import com.jonjackson.xray.core.widget.ScoreWidget
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/** A few times a day, on the phone only: checks for new and updated apps and refreshes the widget. */
class RadarWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as XrayApp
        val s = app.settings.flow.first()
        // With background scanning off, apps are only read when the user opens them.
        val changes = if (!s.scanInBackground) emptyList() else runCatching { Radar(app).check() }.getOrDefault(emptyList())
        Alerts.forChanges(app, changes, s.notifyNew, s.notifyChanges)
        ScoreWidget.refreshFromCache(app)
        return Result.success()
    }

    companion object {
        fun schedule(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("xray-radar", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<RadarWorker>(6, TimeUnit.HOURS).setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build()).build())
        }
    }
}
