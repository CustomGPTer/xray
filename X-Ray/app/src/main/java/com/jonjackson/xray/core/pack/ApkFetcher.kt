// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.pack

import android.content.Context
import com.jonjackson.xray.core.files.ApkFiles
import com.jonjackson.xray.core.files.ImportedApk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

/**
 * Fetches an app that isn't in the daily pack so it can be checked on this phone, then it's deleted.
 * F-Droid apps come straight from f-droid.org; everything else from APKPure. The site sees this phone
 * download that app, the same as visiting it in a browser. Nothing else is sent.
 */
class ApkFetcher(private val ctx: Context, private val files: ApkFiles) {
    class FetchException(msg: String) : Exception(msg)
    private companion object { const val LIMIT = 900L * 1024 * 1024 }

    fun sourceFor(pkg: String, fdroidVc: Long?): Pair<String, String> =
        if (fdroidVc != null) "F-Droid" to "https://f-droid.org/repo/${pkg}_$fdroidVc.apk"
        else "APKPure" to "https://d.apkpure.com/b/APK/$pkg?version=latest"

    suspend fun fetch(pkg: String, fdroidVc: Long?, onProgress: (Long, Long) -> Unit): ImportedApk = withContext(Dispatchers.IO) {
        val (store, url) = sourceFor(pkg, fdroidVc)
        val tmp = File(ctx.cacheDir, "fetch").apply { deleteRecursively(); mkdirs() }.let { File(it, "$pkg.bin") }
        var u = URL(url)
        var c: HttpURLConnection
        var hops = 0
        while (true) {
            c = u.openConnection() as HttpURLConnection
            c.connectTimeout = 20_000; c.readTimeout = 60_000; c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) X-Ray")
            val code = c.responseCode
            if (code in 300..399 && hops++ < 6) { u = URL(u, c.getHeaderField("Location")); c.disconnect(); continue }
            if (code != 200) { c.disconnect(); throw FetchException("$store didn't have this app ($code).") }
            break
        }
        val type = c.contentType ?: ""
        if (type.contains("html")) { c.disconnect(); throw FetchException("$store asked for a browser check, so X-Ray couldn't fetch it.") }
        val total = c.contentLengthLong
        if (total > LIMIT) { c.disconnect(); throw FetchException("This app is over 900 MB, too big to fetch here.") }
        val free = android.os.StatFs(ctx.cacheDir.path).availableBytes
        if (total > 0 && free < total * 2 + 50L * 1024 * 1024) { c.disconnect(); throw FetchException("Not enough free space on this phone to fetch and check this app.") }
        // Cancelling closes the connection at once, even in the middle of a stalled read.
        val stop = coroutineContext[kotlinx.coroutines.Job]?.invokeOnCompletion { if (it != null) runCatching { c.disconnect() } }
        var ok = false
        try {
            c.inputStream.use { ins ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(1 shl 16); var done = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = ins.read(buf); if (n < 0) break
                        out.write(buf, 0, n); done += n
                        // The limit holds even when the server didn't say how big the file is.
                        if (done > LIMIT) throw FetchException("This app is over 900 MB, too big to fetch here.")
                        onProgress(done, total)
                    }
                }
            }
            coroutineContext.ensureActive()
            ok = true
        } finally {
            stop?.dispose(); c.disconnect()
            if (!ok) tmp.delete()  // no partial download is left behind
        }
        val name = c.getHeaderField("Content-Disposition")?.let { Regex("filename=\"?([^\";]+)").find(it)?.groupValues?.get(1) } ?: "$pkg.apk"
        try { files.importDownloaded(tmp, name) } catch (t: Throwable) { tmp.delete(); throw FetchException(t.message ?: "That download wasn't an app.") }
    }
}
