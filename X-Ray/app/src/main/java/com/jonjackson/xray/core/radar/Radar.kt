// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.radar

import android.content.Context
import com.jonjackson.xray.XrayApp
import com.jonjackson.xray.core.perm.Risk
import com.jonjackson.xray.core.xray.PrivacyScore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Something X-Ray noticed about an installed app. */
data class Change(
    val pkg: String, val label: String, val kind: Kind, val at: Long, val score: Int?, val oldScore: Int?,
    val addedKits: List<String>, val addedPerms: List<String>, val version: String,
) {
    enum class Kind { NEW, UPDATED }
    val worse get() = addedKits.isNotEmpty() || addedPerms.isNotEmpty() || (oldScore != null && score != null && score < oldScore)
}

/**
 * Change radar: remembers what each of your apps had, so when one is installed or updated X-Ray can say
 * what's new ("TikTok's update added 2 trackers"). Everything stays on the phone.
 */
class Radar(private val app: XrayApp) {
    private val file = File(app.filesDir, "radar.json")
    private val logFile = File(app.filesDir, "radar-log.json")

    private data class Snap(val update: Long, val version: String, val kits: Set<String>, val perms: Set<String>, val score: Int?)

    private fun load(): MutableMap<String, Snap>? = runCatching {
        if (!file.exists()) return null
        val o = JSONObject(file.readText())
        o.keys().asSequence().associateWith { k ->
            val s = o.getJSONObject(k)
            Snap(s.getLong("u"), s.optString("v"), s.getJSONArray("k").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() },
                s.getJSONArray("p").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }, if (s.has("s")) s.getInt("s") else null)
        }.toMutableMap()
    }.getOrNull()

    private fun save(m: Map<String, Snap>) {
        val o = JSONObject()
        m.forEach { (k, s) -> o.put(k, JSONObject().put("u", s.update).put("v", s.version).put("k", JSONArray(s.kits.toList())).put("p", JSONArray(s.perms.toList())).apply { s.score?.let { put("s", it) } }) }
        File(file.path + ".tmp").apply { writeText(o.toString()); renameTo(file) }
    }

    fun log(): List<Change> = runCatching {
        val a = JSONArray(logFile.readText())
        (0 until a.length()).map { i ->
            val c = a.getJSONObject(i)
            Change(c.getString("p"), c.getString("l"), Change.Kind.valueOf(c.getString("k")), c.getLong("t"),
                if (c.has("s")) c.getInt("s") else null, if (c.has("o")) c.getInt("o") else null,
                c.getJSONArray("ak").let { x -> (0 until x.length()).map { x.getString(it) } },
                c.getJSONArray("ap").let { x -> (0 until x.length()).map { x.getString(it) } }, c.optString("v"))
        }
    }.getOrDefault(emptyList())

    private fun appendLog(cs: List<Change>) {
        if (cs.isEmpty()) return
        val all = (cs + log()).take(40)
        val a = JSONArray()
        all.forEach { c ->
            a.put(JSONObject().put("p", c.pkg).put("l", c.label).put("k", c.kind.name).put("t", c.at).put("v", c.version)
                .put("ak", JSONArray(c.addedKits)).put("ap", JSONArray(c.addedPerms)).apply { c.score?.let { put("s", it) }; c.oldScore?.let { put("o", it) } })
        }
        logFile.writeText(a.toString())
    }

    /** Checks every app you installed. The first run only takes a baseline, so it never reports old apps as new. */
    suspend fun check(): List<Change> = withContext(Dispatchers.IO) {
        app.pack.ready.await()
        val before = load()
        val now = HashMap<String, Snap>()
        val changes = mutableListOf<Change>()
        val apps = app.apps.loadInstalled().filter { !it.isSystem && it.packageName != app.packageName }
        for (e in apps) {
            val prev = before?.get(e.packageName)
            if (prev != null && prev.update == e.lastUpdate) { now[e.packageName] = prev; continue }
            val snap = runCatching {
                val scan = app.scanner.scan(e.packageName, e.lastUpdate, e.apkPaths.map(::File))
                require(scan.complete) { "Code check didn't finish" }  // no score or "no kits" from a partial read
                val r = app.xray.analyseInstalled(e.packageName)
                val score = PrivacyScore.compute(r, scan).score
                app.scanner.putScore(e.packageName, e.lastUpdate, score)
                Snap(e.lastUpdate, e.versionName, scan.hits.map { it.sdk.id }.toSet(), r.perms.filter { it.desc.risk == Risk.HIGH }.map { it.desc.title }.toSet(), score)
            }.getOrNull() ?: continue
            now[e.packageName] = snap
            if (before == null) continue
            val names = { ids: Collection<String> -> ids.mapNotNull { com.jonjackson.xray.core.scan.SdkSignatures.byId[it]?.name } }
            if (prev == null) changes += Change(e.packageName, e.label, Change.Kind.NEW, System.currentTimeMillis(), snap.score, null, names(snap.kits), emptyList(), e.versionName)
            else changes += Change(e.packageName, e.label, Change.Kind.UPDATED, System.currentTimeMillis(), snap.score, prev.score,
                names(snap.kits - prev.kits), (snap.perms - prev.perms).toList(), e.versionName)
        }
        save(now)
        val worth = changes.filter { it.kind == Change.Kind.NEW || it.worse }
        appendLog(worth)
        worth
    }

    companion object {
        fun of(ctx: Context) = Radar(ctx.applicationContext as XrayApp)
    }
}
