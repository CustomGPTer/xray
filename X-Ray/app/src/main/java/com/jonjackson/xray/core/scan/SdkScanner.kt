// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.scan

import android.content.Context
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** What X-Ray remembers about one installed app between runs. */
data class CachedScan(val stamp: Long, val scan: SdkScan, val score: Int?)

/**
 * Disk cache so each app is only scanned again when it updates, or when the daily pack brings new signatures.
 * Holds the kits found and the app's full privacy score, so the list and the X-ray page always agree.
 */
class SdkScanner(ctx: Context) {
    private val file = File(ctx.filesDir, "scan-cache.json")
    private val mutex = Mutex()
    private var cache: MutableMap<String, CachedScan>? = null
    private var cacheSig: String? = null

    private fun load(): MutableMap<String, CachedScan> {
        val sig = SdkSignatures.version
        cache?.let { if (cacheSig == sig) return it }
        val m = HashMap<String, CachedScan>()
        runCatching {
            if (file.exists()) {
                val root = JSONObject(file.readText())
                if (root.optInt("v") == FORMAT && root.optString("sig") == sig) {
                    val apps = root.getJSONObject("apps")
                    for (k in apps.keys()) {
                        val o = apps.getJSONObject(k)
                        val hits = o.getJSONArray("h").let { a ->
                            (0 until a.length()).mapNotNull { i ->
                                val h = a.getJSONArray(i)
                                SdkSignatures.byId[h.getString(0)]?.let { SdkHit(it, h.getInt(1)) }
                            }
                        }
                        m[k] = CachedScan(o.getLong("u"), SdkScan(hits, o.getInt("c"), o.getInt("d")), if (o.has("s")) o.getInt("s") else null)
                    }
                }
            }
        }
        cache = m; cacheSig = sig
        return m
    }

    private fun save(m: Map<String, CachedScan>) {
        val apps = JSONObject()
        for ((k, v) in m) {
            val a = JSONArray()
            v.scan.hits.forEach { a.put(JSONArray().put(it.sdk.id).put(it.classes)) }
            val o = JSONObject().put("u", v.stamp).put("c", v.scan.classCount).put("d", v.scan.dexCount).put("h", a)
            v.score?.let { o.put("s", it) }
            apps.put(k, o)
        }
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(JSONObject().put("v", FORMAT).put("sig", SdkSignatures.version).put("apps", apps).toString())
        tmp.renameTo(file)
    }

    suspend fun cachedFull(key: String, stamp: Long): CachedScan? = mutex.withLock { load()[key]?.takeIf { it.stamp == stamp } }

    suspend fun cached(key: String, stamp: Long): SdkScan? = cachedFull(key, stamp)?.scan

    suspend fun scan(key: String, stamp: Long, apks: List<File>): SdkScan {
        cached(key, stamp)?.let { return it }
        val result = SdkScanEngine.scan(apks)
        // Only a finished check is remembered; an unfinished one is tried again next time.
        if (result.complete) mutex.withLock { val m = load(); m[key] = CachedScan(stamp, result, null); save(m) }
        return result
    }

    suspend fun putScore(key: String, stamp: Long, score: Int) = mutex.withLock {
        val m = load(); val c = m[key] ?: return@withLock
        if (c.stamp == stamp && c.score != score) { m[key] = c.copy(score = score); save(m) }
    }

    /** Every remembered app, for the change radar (what an app had before it updated). */
    suspend fun snapshot(): Map<String, CachedScan> = mutex.withLock { HashMap(load()) }

    suspend fun clear() = mutex.withLock { cache = HashMap(); file.delete() }

    companion object { const val FORMAT = 2 }
}
