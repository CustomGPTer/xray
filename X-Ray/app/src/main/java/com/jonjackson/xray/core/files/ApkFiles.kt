// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.files

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.jonjackson.xray.core.apps.AppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

data class ImportedApk(
    val id: String,
    val displayName: String,
    val basePath: String,
    val splitPaths: List<String>,
    val format: String,
    val sizeBytes: Long,
    val importedAt: Long,
    val label: String? = null,
    val packageName: String? = null,
)

/** Private workspace for files the user opens. Nothing here is ever shared or uploaded. */
class ApkFiles(private val ctx: Context) {
    private val root = File(ctx.filesDir, "workspace/imports").apply { mkdirs() }
    /** Apps X-Ray fetched only to check: a temporary place, never listed in Recent, emptied on every start. */
    private val fetchedRoot = File(ctx.cacheDir, "fetched").apply { mkdirs() }
    private val fetched = java.util.concurrent.ConcurrentHashMap<String, ImportedApk>()
    private val index = File(ctx.filesDir, "workspace/recent.json")

    /** A fetched app still open on screen. */
    fun fetchedItem(id: String): ImportedApk? = fetched[id]

    /**
     * Startup tidy-up: removes fetched copies from earlier sessions, and any checked-file folder the
     * Recent list no longer refers to (dropped off the list, or an import that never finished).
     */
    suspend fun reconcile() = withContext(Dispatchers.IO) {
        fetchedRoot.listFiles()?.forEach { it.deleteRecursively() }
        val keep = recent().map { it.id }.toSet()
        val recentEnough = System.currentTimeMillis() - 10 * 60_000L  // never an import that's still being copied
        root.listFiles()?.forEach { if (it.name !in keep && it.lastModified() < recentEnough) it.deleteRecursively() }
    }

    suspend fun import(uri: Uri): ImportedApk = withContext(Dispatchers.IO) {
        val name = displayName(uri) ?: "file.apk"
        val id = System.currentTimeMillis().toString(36)
        val dir = File(root, id).apply { mkdirs() }
        val raw = File(dir, "source.bin")
        // Copying and indexing are one step: if either fails, nothing is left behind.
        try {
            ctx.contentResolver.openInputStream(uri)?.use { ins -> raw.outputStream().use { ins.copyTo(it, 1 shl 16) } }
                ?: throw IllegalArgumentException("Couldn't open that file.")
            val item = importFile(raw, name, id, dir)
            remember(item)
            item
        } catch (t: Throwable) {
            dir.deleteRecursively(); throw t
        }
    }

    /** A file X-Ray fetched itself to check. Kept only while its X-ray is open. */
    suspend fun importDownloaded(raw: File, name: String): ImportedApk = withContext(Dispatchers.IO) {
        val id = "f" + System.currentTimeMillis().toString(36)
        val dir = File(fetchedRoot, id).apply { mkdirs() }
        try {
            val moved = File(dir, "source.bin"); if (!raw.renameTo(moved)) { raw.copyTo(moved, true); raw.delete() }
            importFile(moved, name, id, dir).also { fetched[id] = it }
        } catch (t: Throwable) { dir.deleteRecursively(); raw.delete(); throw t }
    }

    internal fun importFile(raw: File, name: String, id: String, dir: File): ImportedApk {
        val isZip = raw.inputStream().use { val h = ByteArray(4); it.read(h) == 4 && h[0] == 'P'.code.toByte() && h[1] == 'K'.code.toByte() }
        require(isZip) { "This doesn't look like an APK. APK files are zip archives starting with 'PK'." }
        val apkInside = ZipFile(raw).use { z -> z.entries().toList().filter { !it.isDirectory && it.name.endsWith(".apk", true) && !it.name.contains("..") } }
        val hasManifest = ZipFile(raw).use { it.getEntry("AndroidManifest.xml") != null }
        val result: ImportedApk = if (hasManifest) {
            val base = File(dir, "base.apk"); raw.renameTo(base)
            ImportedApk(id, name, base.path, emptyList(), "APK", base.length(), System.currentTimeMillis())
        } else {
            require(apkInside.isNotEmpty()) {
                if (name.endsWith(".apkm", true)) "This .apkm file is encrypted by the site it came from and can't be opened. Try the .apk or .apks version."
                else "No app found inside this file."
            }
            // Several base APKs mean the bundle holds more than one variant of the app: refuse rather than guess.
            val bases = apkInside.count { File(it.name).name.equals("base.apk", true) }
            require(bases <= 1) { "This bundle holds $bases versions of the app (more than one base.apk), so X-Ray can't tell which one to check." }
            // Every part keeps its own file, even when two parts in different folders share a name.
            val used = HashSet<String>()
            val out = ZipFile(raw).use { z ->
                apkInside.mapIndexed { i, e ->
                    var fname = File(e.name).name
                    if (!used.add(fname.lowercase())) { fname = "${i}_$fname"; used.add(fname.lowercase()) }
                    val f = File(dir, fname)
                    z.getInputStream(e).use { ins -> f.outputStream().use { ins.copyTo(it, 1 shl 16) } }
                    f
                }
            }
            raw.delete()
            val base = out.firstOrNull { it.name.equals("base.apk", true) }
                ?: out.firstOrNull { !it.name.startsWith("split_") && !it.name.startsWith("config.") && !it.name.contains("split", true) }
                ?: out.maxBy { it.length() }
            val fmt = when { name.endsWith(".xapk", true) -> "XAPK"; name.endsWith(".apkm", true) -> "APKM"; else -> "APKS" }
            ImportedApk(id, name, base.path, out.filter { it != base }.map { it.path }, fmt, out.sumOf { it.length() }, System.currentTimeMillis())
        }
        return result
    }

    /** Adds a checked file to Recent (fetched apps are never listed). Files that drop off the list are deleted. */
    suspend fun remember(item: ImportedApk) = withContext(Dispatchers.IO) {
        if (item.id.startsWith("f")) { fetched[item.id] = item; return@withContext }
        val list = recent().filter { it.id != item.id }.toMutableList()
        list.add(0, item)
        save(list.take(30))
        list.drop(30).forEach { File(root, it.id).deleteRecursively() }
    }

    suspend fun forget(id: String) = withContext(Dispatchers.IO) {
        if (id.startsWith("f")) { fetched.remove(id); File(fetchedRoot, id).deleteRecursively(); return@withContext }
        save(recent().filter { it.id != id }); File(root, id).deleteRecursively()
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) { root.deleteRecursively(); root.mkdirs(); index.delete(); fetched.clear(); fetchedRoot.listFiles()?.forEach { it.deleteRecursively() } }

    fun recent(): List<ImportedApk> = runCatching {
        val a = JSONArray(index.readText())
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            ImportedApk(
                o.getString("id"), o.getString("name"), o.getString("base"),
                o.getJSONArray("splits").let { s -> (0 until s.length()).map { s.getString(it) } },
                o.getString("fmt"), o.getLong("size"), o.getLong("at"),
                o.optString("label").ifBlank { null }, o.optString("pkg").ifBlank { null },
            )
        }.filter { File(it.basePath).exists() }
    }.getOrDefault(emptyList())

    private fun save(list: List<ImportedApk>) {
        val a = JSONArray()
        list.forEach {
            a.put(JSONObject().put("id", it.id).put("name", it.displayName).put("base", it.basePath)
                .put("splits", JSONArray(it.splitPaths)).put("fmt", it.format).put("size", it.sizeBytes)
                .put("at", it.importedAt).put("label", it.label ?: "").put("pkg", it.packageName ?: ""))
        }
        index.parentFile?.mkdirs()
        val tmp = File(index.path + ".tmp"); tmp.writeText(a.toString()); if (!tmp.renameTo(index)) { index.writeText(a.toString()); tmp.delete() }
    }

    fun workspaceBytes(): Long = root.walkBottomUp().filter { it.isFile }.sumOf { it.length() }

    private fun displayName(uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')

    /** Saves an installed app to a location the user picked. Split apps are saved as a single .apks bundle. */
    suspend fun export(app: AppEntry, target: Uri) = withContext(Dispatchers.IO) {
        ctx.contentResolver.openOutputStream(target, "w")?.use { os ->
            if (!app.isSplit) File(app.apkPaths.first()).inputStream().use { it.copyTo(os, 1 shl 16) }
            else ZipOutputStream(os).use { zos ->
                app.apkPaths.forEachIndexed { i, p ->
                    val f = File(p)
                    zos.putNextEntry(ZipEntry(if (i == 0) "base.apk" else f.name))
                    f.inputStream().use { it.copyTo(zos, 1 shl 16) }
                    zos.closeEntry()
                }
            }
        } ?: throw IllegalStateException("Couldn't write to that location.")
    }

    companion object {
        fun exportName(app: AppEntry): String {
            val safe = app.label.replace(Regex("[^A-Za-z0-9 ._-]"), "").trim().ifBlank { app.packageName }
            return "$safe ${app.versionName}".trim() + if (app.isSplit) ".apks" else ".apk"
        }
    }
}
