// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.links

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import com.jonjackson.xray.core.apps.AppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * The Edit button. X-Ray has no editing code of its own: it hands a copy of the app to APK Editor,
 * which opens it ready for the ad, tracker and permission removers. Nothing leaves the phone.
 */
object ApkEditorHandoff {
    const val PACKAGE = "com.jonjackson.apkeditor"
    private const val MIME = "application/vnd.android.package-archive"

    fun isInstalled(ctx: Context): Boolean = runCatching {
        ctx.packageManager.getPackageInfo(PACKAGE, PackageManager.PackageInfoFlags.of(0)); true
    }.getOrElse { runCatching { @Suppress("DEPRECATION") ctx.packageManager.getPackageInfo(PACKAGE, 0); true }.getOrDefault(false) }

    /** [paths] are the base APK first, then any split APKs. Split apps go over as one .apks bundle. */
    suspend fun send(ctx: Context, label: String, version: String, paths: List<String>) {
        val file = withContext(Dispatchers.IO) { stage(ctx, label, version, paths) }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.handoff", file)
        val i = Intent(Intent.ACTION_SEND).setPackage(PACKAGE).setType(MIME)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        i.clipData = android.content.ClipData.newRawUri(file.name, uri)
        ctx.startActivity(i)
    }

    suspend fun send(ctx: Context, e: AppEntry) = send(ctx, e.label, e.versionName, e.apkPaths)

    internal fun stage(ctx: Context, label: String, version: String, paths: List<String>): File {
        val dir = File(ctx.cacheDir, "handoff").apply { deleteRecursively(); mkdirs() }
        val safe = label.replace(Regex("[^A-Za-z0-9 ._-]"), "").trim().ifBlank { "app" }
        val split = paths.size > 1
        val out = File(dir, "$safe $version".trim() + if (split) ".apks" else ".apk")
        if (!split) File(paths.first()).copyTo(out, overwrite = true)
        else ZipOutputStream(out.outputStream().buffered()).use { z ->
            paths.forEachIndexed { i, p ->
                val f = File(p)
                z.putNextEntry(ZipEntry(if (i == 0) "base.apk" else f.name))
                f.inputStream().use { it.copyTo(z, 1 shl 16) }
                z.closeEntry()
            }
        }
        return out
    }
}
