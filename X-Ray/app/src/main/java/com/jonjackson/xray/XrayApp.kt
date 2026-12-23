// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray

import android.app.Application
import com.jonjackson.xray.core.apps.AppRepository
import com.jonjackson.xray.core.files.ApkFiles
import com.jonjackson.xray.core.scan.SdkScanner
import com.jonjackson.xray.core.xray.XrayAnalyzer
import com.jonjackson.xray.data.SettingsStore
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class XrayApp : Application(), androidx.work.Configuration.Provider {
    override val workManagerConfiguration: androidx.work.Configuration
        get() = androidx.work.Configuration.Builder().setMinimumLoggingLevel(android.util.Log.ERROR).build()

    val settings by lazy { SettingsStore(this) }
    val apps by lazy { AppRepository(this) }
    val scanner by lazy { SdkScanner(this) }
    val xray by lazy { XrayAnalyzer(this, apps) }
    val files by lazy { ApkFiles(this) }
    val pack by lazy { com.jonjackson.xray.core.pack.PackStore(this) }
    val catalogue by lazy { com.jonjackson.xray.core.pack.Catalogue(pack) }
    val fetcher by lazy { com.jonjackson.xray.core.pack.ApkFetcher(this, files) }
    val radar by lazy { com.jonjackson.xray.core.radar.Radar(this) }
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        com.jonjackson.xray.core.radar.RadarWorker.schedule(this)
        scope.launch { runCatching { files.reconcile() } }
        pack.onInstalled = { runCatching { watchAlerts() } }
        scope.launch {
            pack.loadLocal()
            // A watched app's score is recorded when it's added, so the first change after that is reported.
            launch { settings.flow.map { it.watch }.distinctUntilChanged().collect { baseline(it) } }
            // Keep the daily update in step with the user's choice.
            settings.flow.map { it.updateMode to it.offline }.distinctUntilChanged().collect { (mode, offline) ->
                pack.offline = offline
                com.jonjackson.xray.core.pack.PackWorker.schedule(this@XrayApp, mode, offline)
                if (!offline && mode != com.jonjackson.xray.data.UpdateMode.MANUAL && pack.index() == null)
                    com.jonjackson.xray.core.pack.PackWorker.once(this@XrayApp, mode == com.jonjackson.xray.data.UpdateMode.ANY)
            }
        }
    }

    private val watchPrefs get() = getSharedPreferences("watchscores", MODE_PRIVATE)

    private suspend fun baseline(watch: Set<String>) {
        val p = watchPrefs; val ed = p.edit()
        p.all.keys.filter { it !in watch }.forEach { ed.remove(it) }
        for (pkg in watch) if (!p.contains(pkg)) runCatching { catalogue.entry(pkg)?.score }.getOrNull()?.let { ed.putInt(pkg, it) }
        ed.apply()
    }

    /** After every pack update: tells you, quietly, when an app on your watchlist scores differently. Tapping opens that app. */
    private suspend fun watchAlerts() {
        val s = settings.flow.first()
        val p = watchPrefs; val ed = p.edit()
        for (pkg in s.watch) {
            val e = catalogue.entry(pkg) ?: continue
            val now = e.score ?: continue
            val before = p.getInt(pkg, -1)
            if (before >= 0 && before != now && s.notifyWatch)
                com.jonjackson.xray.core.radar.Alerts.show(this, ("w" + pkg).hashCode(), "${e.name}: score ${if (now < before) "down" else "up"} to $now",
                    "It was $before. Tap to see what changed.", pkg)
            ed.putInt(pkg, now)
        }
        ed.apply()
    }

    /** The opening animation plays once per cold start, not on every rotation. */
    var openingPlayed = false

    /** App lock state for this process: unlocked once, and when the app last went to the background. */
    var unlocked = false
    var hiddenAt = 0L
}
