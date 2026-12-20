// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.pack

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.jonjackson.xray.core.score.PrivacyScoring
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/** One row of the search list: enough to show a result without opening its shard. */
data class NameRow(val pkg: String, val name: String, val dev: String, val score: Int?, val installs: Long, val bucket: Int, val category: String, val fdroid: Boolean)

/** The developer's own "Data safety" answers on Google Play. */
data class DataSafety(val shared: List<String>, val collected: List<String>, val encrypted: Boolean, val deletable: Boolean)

/** Everything the pack knows about one app that isn't on the phone. */
data class CatEntry(
    val pkg: String, val name: String, val dev: String, val category: String, val installs: Long,
    val rank: Int?, val stores: List<String>, val version: String, val summary: String?,
    /** "own" (X-Ray's scan), "exodus" (Exodus Privacy's report) or "fdroid" (F-Droid's listing). Null: not checked yet. */
    val source: String?, val checkedOn: String?, val checkedVersion: String?,
    val score: Int?, val lines: List<Pair<String, Int>>, val perms: List<String>,
    val ads: List<Pair<String, Int>>, val trackers: List<Pair<String, Int>>,
    val open: Int, val failed: List<String>, val antiFeatures: List<String>,
    val dataSafety: DataSafety?, val fdroidVersionCode: Long?, val alsoExodus: Boolean,
) {
    val grade get() = score?.let(PrivacyScoring::grade)
    val onPlay get() = "play" in stores
    val onFdroid get() = "fdroid" in stores
}

/** Reads the daily pack on the phone. Searching never leaves the phone. */
class Catalogue(private val store: PackStore) {
    @Volatile private var names: List<NameRow>? = null
    @Volatile private var namesFile: String? = null
    private val shards = object : LinkedHashMap<Int, Map<String, CatEntry>>(8, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<Int, Map<String, CatEntry>>) = size > 6
    }
    private val iconBundles = object : LinkedHashMap<Int, ByteArray>(8, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<Int, ByteArray>) = size > 4
    }

    val available: Boolean get() = store.index()?.optJSONObject("names") != null

    suspend fun names(): List<NameRow> = withContext(Dispatchers.IO) {
        val idx = store.index() ?: return@withContext emptyList()
        val f = idx.optJSONObject("names")?.getString("file") ?: return@withContext emptyList()
        names?.takeIf { namesFile == f }?.let { return@withContext it }
        val a = JSONArray(store.gunzip(File(store.dir, f)))
        val list = (0 until a.length()).map { i ->
            val r = a.getJSONArray(i)
            NameRow(r.getString(0), r.getString(1), r.optString(2), r.optInt(3, -1).takeIf { it >= 0 }, r.optLong(4), r.optInt(5),
                r.optString(6, ""), r.optInt(7, 0) == 1)
        }
        synchronized(shards) { shards.clear() }
        names = list; namesFile = f
        list
    }

    /** Best matches first: exact name, name starting with the words, then anywhere; popular apps first within each. */
    suspend fun search(q: String, limit: Int = 60): List<NameRow> = withContext(Dispatchers.Default) {
        val t = q.trim().lowercase()
        if (t.isEmpty()) return@withContext emptyList()
        val words = t.split(Regex("\\s+"))
        names().mapNotNull { r ->
            val n = r.name.lowercase(); val p = r.pkg.lowercase()
            val rank = when {
                n == t || p == t -> 0
                n.startsWith(t) -> 1
                n.split(Regex("[^a-z0-9]+")).any { it.startsWith(t) } -> 2
                words.all { n.contains(it) } -> 3
                p.contains(t) || r.dev.lowercase().contains(t) -> 4
                else -> return@mapNotNull null
            }
            r to rank
        }.sortedWith(compareBy<Pair<NameRow, Int>> { it.second }.thenByDescending { it.first.installs }).take(limit).map { it.first }
    }

    suspend fun row(pkg: String): NameRow? = names().firstOrNull { it.pkg == pkg }

    suspend fun entry(pkg: String): CatEntry? = withContext(Dispatchers.IO) {
        val idx = store.index() ?: return@withContext null
        val b = bucketOf(pkg, idx.optInt("buckets", 64))
        val map = synchronized(shards) { shards[b] } ?: run {
            val f = idx.getJSONArray("shards").let { a -> (0 until a.length()).map { a.getJSONObject(it) }.firstOrNull { it.getInt("b") == b } } ?: return@withContext null
            val a = JSONArray(store.gunzip(File(store.dir, f.getString("file"))))
            val m = (0 until a.length()).associate { i -> parse(a.getJSONObject(i)).let { it.pkg to it } }
            synchronized(shards) { shards[b] = m }; m
        }
        map[pkg]
    }

    suspend fun icon(pkg: String): ImageBitmap? = withContext(Dispatchers.IO) {
        val idx = store.index() ?: return@withContext null
        val b = bucketOf(pkg, idx.optInt("buckets", 64))
        val bytes = synchronized(iconBundles) { iconBundles[b] } ?: run {
            val f = idx.optJSONArray("icons")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.firstOrNull { it.getInt("b") == b } } ?: return@withContext null
            File(store.dir, f.getString("file")).takeIf { it.exists() }?.readBytes()?.also { synchronized(iconBundles) { iconBundles[b] = it } } ?: return@withContext null
        }
        Bundles.one(bytes, pkg)?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() }
    }

    /** Better-scoring apps that do the same job, popular ones first. */
    suspend fun alternatives(pkg: String, category: String, score: Int?, limit: Int = 4): List<NameRow> {
        if (category.isBlank()) return emptyList()
        val floor = (score ?: 0) + 10
        return names().filter { it.pkg != pkg && it.category.equals(category, true) && (it.score ?: -1) >= floor && (it.installs >= 1_000_000 || it.fdroid) }
            .sortedWith(compareByDescending<NameRow> { (it.score ?: 0) / 10 }.thenByDescending { it.installs }).take(limit)
    }

    companion object {
        /** Same as the pack builder: first 4 hex digits of SHA-256(package), mod the bucket count. */
        fun bucketOf(pkg: String, buckets: Int = 64): Int {
            val d = MessageDigest.getInstance("SHA-256").digest(pkg.toByteArray())
            return (((d[0].toInt() and 0xFF) shl 8) or (d[1].toInt() and 0xFF)) % buckets
        }

        fun parse(o: JSONObject): CatEntry {
            fun strs(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
            fun hits(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getJSONArray(it).let { h -> h.getString(0) to h.optInt(1) } } } ?: emptyList()
            val ds = o.optJSONObject("ds")?.let { d ->
                DataSafety(d.optJSONArray("shared")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
                    d.optJSONArray("collected")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
                    d.optBoolean("enc"), d.optBoolean("del"))
            }
            return CatEntry(
                pkg = o.getString("p"), name = o.optString("n", o.getString("p")), dev = o.optString("d"), category = o.optString("c"),
                installs = o.optLong("i"), rank = if (o.isNull("r")) null else o.optInt("r"), stores = strs("st"), version = o.optString("v"),
                summary = o.optString("sm").ifBlank { null },
                source = o.optString("src").ifBlank { null }, checkedOn = o.optString("at").ifBlank { null }, checkedVersion = o.optString("cv").ifBlank { null },
                score = if (o.has("s")) o.getInt("s") else null,
                lines = o.optJSONArray("l")?.let { a -> (0 until a.length()).map { a.getJSONArray(it).let { l -> l.getString(0) to l.getInt(1) } } } ?: emptyList(),
                perms = strs("pm").map { if ('.' in it) it else "android.permission.$it" },
                ads = hits("ad"), trackers = hits("tk"), open = o.optInt("o"),
                failed = o.optJSONArray("f")?.let { a -> (0 until a.length()).map { a.getJSONArray(it).getString(0) } } ?: emptyList(),
                antiFeatures = strs("af"), dataSafety = ds, fdroidVersionCode = if (o.has("fv")) o.getLong("fv") else null, alsoExodus = o.optInt("ex") == 1,
            )
        }
    }
}
