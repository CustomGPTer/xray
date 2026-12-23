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
        // The user's choice is read when the work runs, not when it was queued: Offline means no connection at all.
        val s = app.settings.flow.first()
        val asked = inputData.getBoolean(KEY_ASKED, false)
        if (s.offline || (s.updateMode == UpdateMode.MANUAL && !asked)) return Result.success()
        val updated = app.pack.update()
        return if (updated || app.pack.status.value.error == null) Result.success() else Result.retry()
    }

    companion object {
        private const val DAILY = "xray-pack-daily"
        private const val NOW = "xray-pack-now"

        private const val KEY_ASKED = "asked"

        fun schedule(ctx: Context, mode: UpdateMode, offline: Boolean) {
            val wm = WorkManager.getInstance(ctx)
            // Turning on Offline or manual updates also drops a first download still waiting for a connection.
            if (offline || mode == UpdateMode.MANUAL) { wm.cancelUniqueWork(DAILY); wm.cancelUniqueWork(NOW); return }
            val c = Constraints.Builder()
                .setRequiredNetworkType(if (mode == UpdateMode.WIFI) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true).build()
            wm.enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<PackWorker>(24, TimeUnit.HOURS, 4, TimeUnit.HOURS).setConstraints(c).build())
        }

        /** First run, or "Update now": as soon as there's a connection the user allows. */
        fun once(ctx: Context, anyNetwork: Boolean) {
            val c = Constraints.Builder().setRequiredNetworkType(if (anyNetwork) NetworkType.CONNECTED else NetworkType.UNMETERED).build()
            WorkManager.getInstance(ctx).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<PackWorker>().setConstraints(c).build())
        }
    }
}
