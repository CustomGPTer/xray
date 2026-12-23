// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jonjackson.xray.XrayApp
import com.jonjackson.xray.core.apps.AppEntry
import com.jonjackson.xray.core.files.ImportedApk
import com.jonjackson.xray.core.scan.SdkScan
import com.jonjackson.xray.data.AppScope
import com.jonjackson.xray.data.AppSettings
import com.jonjackson.xray.data.SortBy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File

enum class AppFilter(val label: String) {
    ADS("Has ads"), TRACKERS("Has trackers"), RISKY("Risky permissions"), SPLIT("Split APK"),
    DEBUGGABLE("Debuggable"), OFFLINE("No internet"), DISABLED("Disabled")
}

data class ListState(
    val scope: AppScope = AppScope.USER,
    val query: String = "",
    val filters: Set<AppFilter> = emptySet(),
    val sort: SortBy = SortBy.NAME,
    val descending: Boolean = false,
)

data class ScanProgress(val done: Int = 0, val total: Int = 0) {
    val running get() = total > 0 && done < total
    val fraction get() = if (total == 0) 0f else done / total.toFloat()
}

/** The whole phone at a glance: the average score of your own apps, and what was found in them. */
data class PhoneSummary(
    val score: Int?,
    val scored: Int,
    val total: Int,
    val withAds: Int,
    val withTrackers: Int,
    val adKits: Int,
    val trackerKits: Int,
    val worst: List<AppEntry>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val a = app as XrayApp

    val settings: StateFlow<AppSettings> = a.settings.flow.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _apps = MutableStateFlow<List<AppEntry>?>(null)
    val apps = _apps.asStateFlow()
    private val _scans = MutableStateFlow<Map<String, SdkScan>>(emptyMap())
    val scans = _scans.asStateFlow()
    /** Full privacy score per app — the same number its X-ray page shows. */
    private val _scores = MutableStateFlow<Map<String, Int>>(emptyMap())
    val scores = _scores.asStateFlow()
    private val _progress = MutableStateFlow(ScanProgress())
    val progress = _progress.asStateFlow()
    private val _list = MutableStateFlow(ListState())
    val list = _list.asStateFlow()
    private val _recent = MutableStateFlow<List<ImportedApk>>(emptyList())
    val recent = _recent.asStateFlow()
    private val _refreshing = MutableStateFlow(false)
    val refreshing = _refreshing.asStateFlow()

    val visible: StateFlow<List<AppEntry>> = combine(_apps, _list, _scans, _scores) { apps, l, scans, scores -> filterSort(apps.orEmpty(), l, scans, scores) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val summary: StateFlow<PhoneSummary?> = combine(_apps, _scans, _scores) { apps, scans, scores -> summarise(apps, scans, scores) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _changes = MutableStateFlow<List<com.jonjackson.xray.core.radar.Change>>(emptyList())
    val changes = _changes.asStateFlow()
    fun refreshChanges() = viewModelScope.launch(Dispatchers.IO) { _changes.value = a.radar.log() }

    private var scanJob: Job? = null

    /** Two low-priority threads so scanning never competes with scrolling. */
    private val scanDispatcher = java.util.concurrent.Executors.newFixedThreadPool(2) { r ->
        Thread({ android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND); r.run() }, "sdk-scan").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    override fun onCleared() { scanDispatcher.close() }
    private var frozen = false

    /** Test/preview hook: show fixed data instead of reading the phone. */
    internal fun preview(apps: List<AppEntry>, scans: Map<String, SdkScan>, scores: Map<String, Int>, progress: ScanProgress = ScanProgress()) {
        frozen = true; scanJob?.cancel()
        _apps.value = apps; _scans.value = scans; _scores.value = scores; _progress.value = progress
    }

    init {
        refreshChanges()
        // Keep the home-screen widget in step with the phone score.
        // Also cleared when nothing is scored and no check is running (after "Check all apps again", for example).
        viewModelScope.launch {
            combine(summary, _progress) { sm, p -> sm to p }.collect { (sm, p) ->
                if (sm != null && !frozen && (sm.scored > 0 || (!p.running && scanJob?.isActive != true))) com.jonjackson.xray.core.widget.ScoreWidget.save(a, sm.score, sm.scored)
            }
        }
        // When a new pack brings new kits, every app is checked again for them.
        viewModelScope.launch {
            var last = com.jonjackson.xray.core.scan.SdkSignatures.version
            a.pack.status.collect { if (com.jonjackson.xray.core.scan.SdkSignatures.version != last) { last = com.jonjackson.xray.core.scan.SdkSignatures.version; if (!frozen) _apps.value?.let { startScan(it) } } }
        }
        viewModelScope.launch {
            val s = a.settings.flow.first()
            _list.value = ListState(scope = s.defaultScope, sort = s.sortBy, descending = s.sortDescending)
            load()
        }
        // Turning background checks off stops a check already running; turning them on starts one.
        viewModelScope.launch {
            var last: Boolean? = null
            a.settings.flow.collect { s ->
                val on = s.scanInBackground
                if (last != null && on != last && !frozen) {
                    if (!on) { scanJob?.cancel(); _progress.value = ScanProgress() } else _apps.value?.let { startScan(it) }
                }
                last = on
            }
        }
        refreshRecent()
    }

    fun load(force: Boolean = false) = viewModelScope.launch {
        if (force) _refreshing.value = true
        a.pack.ready.await() // scan with the pack's extra kits from the start
        val list = runCatching { a.apps.loadInstalled() }.getOrDefault(emptyList())
        if (frozen) return@launch
        _apps.value = list
        _refreshing.value = false
        startScan(list)
    }

    /**
     * When X-Ray comes back on screen: picks up apps installed, removed or updated meanwhile, and new changes.
     * Only apps that actually changed are checked; nothing restarts if the list is the same.
     */
    fun refreshOnResume() = viewModelScope.launch {
        if (frozen || _apps.value == null) return@launch
        refreshChanges(); refreshRecent()
        val list = runCatching { a.apps.loadInstalled() }.getOrNull() ?: return@launch
        val before = _apps.value.orEmpty().associate { it.packageName to it.lastUpdate }
        val after = list.associate { it.packageName to it.lastUpdate }
        if (before != after) { _apps.value = list; startScan(list) }
    }

    private fun startScan(list: List<AppEntry>, once: Boolean = false) {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            // Cached results first — instant.
            val cached = HashMap<String, SdkScan>()
            val cachedScores = HashMap<String, Int>()
            for (e in list) a.scanner.cachedFull(e.packageName, e.lastUpdate)?.let { c ->
                cached[e.packageName] = c.scan; c.score?.let { cachedScores[e.packageName] = it }
            }
            _scans.value = cached; _scores.value = cachedScores
            // "Check all apps again" runs once even with background checks off; otherwise the setting decides.
            if (!once && !a.settings.flow.first().scanInBackground) { _progress.value = ScanProgress(); return@launch }
            val todo = list.filter { it.packageName !in cachedScores }
                .sortedWith(compareBy<AppEntry> { it.isSystem }.thenBy { it.sizeBytes })
            _progress.value = ScanProgress(0, todo.size)
            val sem = Semaphore(2)
            val pending = HashMap<String, SdkScan>()
            val pendingScores = HashMap<String, Int>()
            var lastFlush = 0L
            val jobs = todo.map { e ->
                launch(scanDispatcher) {
                    sem.withPermit {
                        val r = runCatching { a.scanner.scan(e.packageName, e.lastUpdate, e.apkPaths.map(::File)) }.getOrNull()
                        val sc = r?.let { fullScore(e, it) }
                        synchronized(pending) {
                            if (r != null) pending[e.packageName] = r
                            if (sc != null) pendingScores[e.packageName] = sc
                            _progress.update { it.copy(done = it.done + 1) }
                            val now = System.currentTimeMillis()
                            if (now - lastFlush > 350 || _progress.value.done == todo.size) {
                                lastFlush = now
                                val batch = HashMap(pending); pending.clear()
                                val sb = HashMap(pendingScores); pendingScores.clear()
                                _scans.update { it + batch }; _scores.update { it + sb }
                            }
                        }
                    }
                }
            }
            jobs.forEach { it.join() }
            synchronized(pending) {
                if (pending.isNotEmpty()) { val b = HashMap(pending); pending.clear(); _scans.update { it + b } }
                if (pendingScores.isNotEmpty()) { val b = HashMap(pendingScores); pendingScores.clear(); _scores.update { it + b } }
            }
        }
    }

    /** The full score: permissions, kits, open parts and security checks — exactly what the X-ray page shows. */
    private suspend fun fullScore(e: AppEntry, scan: SdkScan): Int? = if (!scan.complete) null else runCatching {
        val r = a.xray.analyseInstalled(e.packageName)
        val v = com.jonjackson.xray.core.xray.PrivacyScore.compute(r, scan).score
        a.scanner.putScore(e.packageName, e.lastUpdate, v); v
    }.getOrNull()

    /** Called by the X-ray page so the list shows the same number straight away. */
    fun reportScore(pkg: String, score: Int) { if (_scores.value[pkg] != score) _scores.update { it + (pkg to score) } }

    /** Scan a single app right now (used by the X-ray page if the background scan hasn't reached it). */
    /** [force] runs the check again even when an unfinished result is held (the "Try again" button). */
    suspend fun scanNow(e: AppEntry, force: Boolean = false): SdkScan {
        _scans.value[e.packageName]?.let { if (it.complete || !force) return it }
        val r = withContext(Dispatchers.IO) { a.scanner.scan(e.packageName, e.lastUpdate, e.apkPaths.map(::File)) }
        _scans.update { it + (e.packageName to r) }
        if (r.complete) fullScore(e, r)?.let { reportScore(e.packageName, it) }
        return r
    }

    fun setScope(s: AppScope) = _list.update { it.copy(scope = s) }
    fun setQuery(q: String) = _list.update { it.copy(query = q) }
    fun toggleFilter(f: AppFilter) = _list.update { it.copy(filters = if (f in it.filters) it.filters - f else it.filters + f) }
    fun clearFilters() = _list.update { it.copy(filters = emptySet()) }
    fun setSort(s: SortBy, desc: Boolean) {
        _list.update { it.copy(sort = s, descending = desc) }
        viewModelScope.launch { a.settings.update { it.copy(sortBy = s, sortDescending = desc) } }
    }

    fun refreshRecent() = viewModelScope.launch(Dispatchers.IO) { _recent.value = a.files.recent() }

    fun rescanAll() = viewModelScope.launch {
        a.scanner.clear(); _scans.value = emptyMap(); _scores.value = emptyMap(); _apps.value?.let { startScan(it, once = true) }
    }

    companion object {
        fun summarise(apps: List<AppEntry>?, scans: Map<String, SdkScan>, scores: Map<String, Int>): PhoneSummary? {
            apps ?: return null
            val mine = apps.filter { !it.isSystem }
            val scored = mine.mapNotNull { e -> scores[e.packageName]?.let { e to it } }
            val sc = mine.mapNotNull { scans[it.packageName] }
            return PhoneSummary(
                score = if (scored.isEmpty()) null else scored.map { it.second }.average().toInt(),
                scored = scored.size, total = mine.size,
                withAds = sc.count { it.ads.isNotEmpty() }, withTrackers = sc.count { it.trackers.isNotEmpty() },
                adKits = sc.flatMap { it.ads }.map { it.sdk.id }.distinct().size,
                trackerKits = sc.flatMap { it.trackers }.map { it.sdk.id }.distinct().size,
                worst = scored.sortedBy { it.second }.take(5).map { it.first },
            )
        }

        fun filterSort(apps: List<AppEntry>, l: ListState, scans: Map<String, SdkScan>, scores: Map<String, Int> = emptyMap()): List<AppEntry> {
            val q = l.query.trim().lowercase()
            val out = apps.asSequence()
                .filter { when (l.scope) { AppScope.ALL -> true; AppScope.SYSTEM -> it.isSystem; AppScope.USER -> !it.isSystem } }
                .filter { q.isEmpty() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
                .filter { e ->
                    l.filters.all { f ->
                        when (f) {
                            AppFilter.ADS -> scans[e.packageName]?.ads?.isNotEmpty() == true
                            AppFilter.TRACKERS -> scans[e.packageName]?.trackers?.isNotEmpty() == true
                            AppFilter.RISKY -> e.riskyPermCount > 0
                            AppFilter.SPLIT -> e.isSplit
                            AppFilter.DEBUGGABLE -> e.debuggable
                            AppFilter.OFFLINE -> !e.hasInternet
                            AppFilter.DISABLED -> !e.enabled
                        }
                    }
                }.toList()
            val cmp: Comparator<AppEntry> = when (l.sort) {
                SortBy.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.label }
                SortBy.SIZE -> compareBy { it.sizeBytes }
                SortBy.INSTALLED -> compareBy { it.firstInstall }
                SortBy.UPDATED -> compareBy { it.lastUpdate }
                SortBy.TARGET_SDK -> compareBy { it.targetSdk }
                SortBy.RISK -> compareBy<AppEntry> { scores[it.packageName] ?: 101 }.thenByDescending { it.riskyPermCount }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
            }
            val defaultDesc = l.sort in setOf(SortBy.SIZE, SortBy.INSTALLED, SortBy.UPDATED)
            val sorted = out.sortedWith(cmp)
            return if (l.descending xor defaultDesc) sorted.reversed() else sorted
        }
    }
}
