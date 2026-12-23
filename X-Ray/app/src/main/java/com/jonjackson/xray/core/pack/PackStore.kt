// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.pack

import android.content.Context
import com.jonjackson.xray.core.scan.SdkBrand
import com.jonjackson.xray.core.scan.SdkBrands
import com.jonjackson.xray.core.scan.SdkCategory
import com.jonjackson.xray.core.scan.SdkKind
import com.jonjackson.xray.core.scan.SdkSignature
import com.jonjackson.xray.core.scan.SdkSignatures
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

/** What the phone has from the daily pack. */
data class PackStatus(
    val date: String? = null,
    val generated: String? = null,
    val apps: Int = 0,
    val scored: Int = 0,
    val kits: Int = 0,
    val checkedAt: Long = 0,
    val updating: Boolean = false,
    val error: String? = null,
)

class PackException(msg: String) : Exception(msg)

/**
 * The signed daily pack: extra kits to look for, company logos, and the catalogue of apps to search
 * before installing. The only thing ever sent is a plain request for these files: no ID, no cookies,
 * nothing about the phone or its apps.
 */
class PackStore(private val ctx: Context, private val base: String = BASE) {
    val dir = File(ctx.filesDir, "pack").apply { mkdirs() }
    private val mutex = Mutex()
    private val _status = MutableStateFlow(PackStatus())
    val status = _status.asStateFlow()

    /** Completes once whatever pack the phone already has is loaded, so scanning uses its kits from the start. */
    val ready = CompletableDeferred<Unit>()

    private val prefs get() = ctx.getSharedPreferences("pack", Context.MODE_PRIVATE)

    suspend fun loadLocal() = withContext(Dispatchers.IO) {
        mutex.withLock {
            // A stored pack with a missing or damaged file is noted, and the next update repairs it.
            runCatching { readIndex()?.let { apply(it) } }.onFailure { _status.value = _status.value.copy(error = "Some pack files are missing. They'll be downloaded again at the next update.") }
            _status.value = _status.value.copy(checkedAt = prefs.getLong("checked", 0))
        }
        ready.complete(Unit)
    }

    fun index(): JSONObject? = readIndex()

    private fun readIndex(): JSONObject? {
        val f = File(dir, "index.json"); val s = File(dir, "index.sig")
        if (!f.exists() || !s.exists()) return null
        val bytes = f.readBytes()
        // Checked again on every start, in case the stored copy was changed.
        if (!PackVerifier.verify(bytes, s.readText())) return null
        return JSONObject(String(bytes))
    }

    private fun fileOf(o: JSONObject) = File(dir, o.getString("file"))

    /** Set from the Offline setting: while true, nothing is downloaded, even part-way through an update. */
    @Volatile var offline: Boolean = false

    /** Runs after every update that installed something new, whatever started it (daily, first run or "Update now"). */
    @Volatile var onInstalled: (suspend () -> Unit)? = null

    private fun valid(f: JSONObject): Boolean = runCatching {
        val t = fileOf(f); t.exists() && t.length() == f.getLong("size") && PackVerifier.sha256(t.readBytes()) == f.getString("sha256")
    }.getOrDefault(false)

    /** Downloads today's pack if it's newer, and repairs any missing or damaged local file. Returns true when something was installed. */
    suspend fun update(): Boolean {
        val installed = withContext(Dispatchers.IO) {
            mutex.withLock {
                _status.value = _status.value.copy(updating = true, error = null)
                try {
                    if (offline) throw PackException("Offline mode is on, so nothing was downloaded.")
                    val idxBytes = get("index.json")
                    val sig = String(get("index.sig"))
                    if (!PackVerifier.verify(idxBytes, sig)) throw PackException("The update wasn't signed by torusapps.com, so it was ignored.")
                    val idx = JSONObject(String(idxBytes))
                    val current = readIndex()
                    // An older or same pack is only skipped when every file it needs is still here and intact.
                    if (current != null && current.optString("generated") >= idx.getString("generated") && needed(current).all(::valid)) {
                        prefs.edit().putLong("checked", System.currentTimeMillis()).apply()
                        _status.value = _status.value.copy(updating = false, checkedAt = System.currentTimeMillis())
                        return@withLock false
                    }
                    val use = if (current != null && current.optString("generated") > idx.getString("generated")) current else idx
                    val useBytes = if (use === idx) idxBytes else File(dir, "index.json").readBytes()
                    val useSig = if (use === idx) sig else File(dir, "index.sig").readText()
                    val files = needed(use)
                    for (f in files) {
                        if (valid(f)) continue
                        if (offline) throw PackException("Offline mode was turned on, so the update was stopped.")
                        val target = fileOf(f)
                        val b = get(f.getString("file"))
                        if (b.size.toLong() != f.getLong("size") || PackVerifier.sha256(b) != f.getString("sha256")) throw PackException("A pack file didn't match its checksum, so the update was stopped.")
                        target.parentFile?.mkdirs()
                        File(target.path + ".tmp").apply { writeBytes(b); if (!renameTo(target)) { target.writeBytes(b); delete() } }
                    }
                    File(dir, "index.json.tmp").apply { writeBytes(useBytes); renameTo(File(dir, "index.json")) }
                    File(dir, "index.sig.tmp").apply { writeText(useSig); renameTo(File(dir, "index.sig")) }
                    val keep = files.map { it.getString("file") }.toSet()
                    for (sub in listOf("c", "i", "k", "l", "n")) File(dir, sub).listFiles()?.forEach { if ("$sub/${it.name}" !in keep) it.delete() }
                    File(dir, "logos/.from").delete()  // logos are re-unpacked from the file now on disk
                    apply(use)
                    prefs.edit().putLong("checked", System.currentTimeMillis()).apply()
                    _status.value = _status.value.copy(updating = false, checkedAt = System.currentTimeMillis())
                    generation.value = generation.value + 1
                    true
                } catch (t: Throwable) {
                    _status.value = _status.value.copy(updating = false, error = (t as? PackException)?.message ?: "Couldn't reach torusapps.com. It will try again later.")
                    false
                }
            }
        }
        if (installed) runCatching { onInstalled?.invoke() }
        return installed
    }

    /** Goes up each time new pack files are installed, so cached catalogue data is reloaded. */
    val generation = MutableStateFlow(0)

    private fun needed(idx: JSONObject): List<JSONObject> = buildList {
        for (k in listOf("sigs", "logos", "names")) idx.optJSONObject(k)?.let(::add)
        for (k in listOf("shards", "icons")) idx.optJSONArray(k)?.let { a -> for (i in 0 until a.length()) add(a.getJSONObject(i)) }
    }

    private fun get(name: String): ByteArray {
        val c = URL("$base$name").openConnection() as HttpURLConnection
        c.connectTimeout = 15_000; c.readTimeout = 30_000
        c.useCaches = false
        c.instanceFollowRedirects = false
        c.setRequestProperty("User-Agent", "X-Ray")
        try {
            if (c.responseCode != 200) throw PackException("torusapps.com answered ${c.responseCode}.")
            return c.inputStream.use { it.readBytes() }
        } finally { c.disconnect() }
    }

    fun gunzip(f: File): String = GZIPInputStream(f.inputStream()).use { String(it.readBytes()) }

    /** Loads the pack's kits into the scanner and writes the company logos where [SdkLogo] finds them. */
    private fun apply(idx: JSONObject) {
        idx.optJSONObject("sigs")?.let { s ->
            val o = JSONObject(gunzip(fileOf(s)))
            val a = o.getJSONArray("extra")
            val list = (0 until a.length()).mapNotNull { i ->
                val e = a.getJSONObject(i)
                runCatching {
                    SdkSignature(e.getString("id"), e.getString("name"), SdkKind.valueOf(e.getString("kind")), SdkCategory.valueOf(e.getString("cat")),
                        e.getJSONArray("prefixes").let { p -> (0 until p.length()).map { p.getString(it) } }, e.getString("about"))
                }.getOrNull()
            }
            SdkSignatures.use(o.getString("version"), list)
            val b = o.optJSONObject("brands") ?: JSONObject()
            SdkBrands.use(b.keys().asSequence().associateWith { k -> b.getJSONObject(k).let { SdkBrand(it.getString("company"), it.getLong("colour"), it.optString("domain")) } })
        }
        idx.optJSONObject("logos")?.let { l ->
            val f = fileOf(l)
            val marker = File(dir, "logos/.from")
            if (marker.takeIf { it.exists() }?.readText() != f.name) {
                val out = File(dir, "logos").apply { deleteRecursively(); mkdirs() }
                Bundles.read(f.readBytes()).forEach { (id, png) -> File(out, "${id.replace(Regex("[^a-z0-9_]"), "_")}.png").writeBytes(png) }
                marker.writeText(f.name)
            }
        }
        _status.value = _status.value.copy(
            date = idx.optString("date"), generated = idx.optString("generated"),
            apps = idx.optInt("count"), scored = idx.optInt("scored"), kits = SdkSignatures.all.size,
        )
    }

    companion object { const val BASE = "https://torusapps.com/xray/pack/" }
}

/** A bundle is a 4-byte header length, a JSON header {name: [offset, length]}, then the pictures. */
object Bundles {
    fun read(b: ByteArray): Map<String, ByteArray> {
        val n = ((b[0].toInt() and 0xFF) shl 24) or ((b[1].toInt() and 0xFF) shl 16) or ((b[2].toInt() and 0xFF) shl 8) or (b[3].toInt() and 0xFF)
        val head = JSONObject(String(b, 4, n)); val start = 4 + n
        return head.keys().asSequence().associateWith { k -> head.getJSONArray(k).let { b.copyOfRange(start + it.getInt(0), start + it.getInt(0) + it.getInt(1)) } }
    }

    fun one(b: ByteArray, name: String): ByteArray? {
        val n = ((b[0].toInt() and 0xFF) shl 24) or ((b[1].toInt() and 0xFF) shl 16) or ((b[2].toInt() and 0xFF) shl 8) or (b[3].toInt() and 0xFF)
        val a = JSONObject(String(b, 4, n)).optJSONArray(name) ?: return null
        return b.copyOfRange(4 + n + a.getInt(0), 4 + n + a.getInt(0) + a.getInt(1))
    }
}

@Suppress("unused") private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
