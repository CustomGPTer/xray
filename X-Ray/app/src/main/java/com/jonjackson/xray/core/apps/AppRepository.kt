// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.apps

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.jonjackson.xray.core.perm.PermissionCatalog
import com.jonjackson.xray.core.perm.Risk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class AppEntry(
    val packageName: String,
    val label: String,
    val versionName: String,
    val versionCode: Long,
    val isSystem: Boolean,
    val isUpdatedSystem: Boolean,
    val splitCount: Int,
    val targetSdk: Int,
    val minSdk: Int,
    val sizeBytes: Long,
    val firstInstall: Long,
    val lastUpdate: Long,
    val debuggable: Boolean,
    val enabled: Boolean,
    val permCount: Int,
    val riskyPermCount: Int,
    val hasInternet: Boolean,
    val apkPaths: List<String>,
) {
    val isSplit get() = splitCount > 0
    val scanKey get() = "$packageName@$lastUpdate"
}

class AppRepository(private val ctx: Context) {
    private val pm: PackageManager = ctx.packageManager

    @Suppress("DEPRECATION")
    suspend fun loadInstalled(): List<AppEntry> = withContext(Dispatchers.IO) {
        val flags = PackageManager.GET_PERMISSIONS
        val list: List<PackageInfo> = if (Build.VERSION.SDK_INT >= 33)
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags.toLong()))
        else pm.getInstalledPackages(flags)
        list.mapNotNull { pi -> runCatching { toEntry(pi) }.getOrNull() }
    }

    fun toEntry(pi: PackageInfo, overrideLabel: String? = null): AppEntry {
        val ai = pi.applicationInfo ?: throw IllegalStateException("no app info")
        val paths = buildList {
            ai.sourceDir?.let { add(it) }
            ai.splitSourceDirs?.let { addAll(it) }
        }
        val size = paths.sumOf { runCatching { File(it).length() }.getOrDefault(0L) }
        val perms = pi.requestedPermissions?.toList().orEmpty()
        val risky = perms.count { (PermissionCatalog.known[it]?.risk ?: Risk.NONE) == Risk.HIGH }
        return AppEntry(
            packageName = pi.packageName,
            label = overrideLabel ?: runCatching { ai.loadLabel(pm).toString() }.getOrDefault(pi.packageName),
            versionName = pi.versionName ?: "—",
            versionCode = pi.longVersionCode,
            isSystem = ai.flags and ApplicationInfo.FLAG_SYSTEM != 0,
            isUpdatedSystem = ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0,
            splitCount = ai.splitSourceDirs?.size ?: 0,
            targetSdk = ai.targetSdkVersion,
            minSdk = ai.minSdkVersion,
            sizeBytes = size,
            firstInstall = pi.firstInstallTime,
            lastUpdate = pi.lastUpdateTime,
            debuggable = ai.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
            enabled = ai.enabled,
            permCount = perms.size,
            riskyPermCount = risky,
            hasInternet = "android.permission.INTERNET" in perms,
            apkPaths = paths,
        )
    }

    // ---- icons ----
    private val icons = object : LruCache<String, ImageBitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    suspend fun icon(packageName: String, archivePath: String? = null, sizePx: Int = 144): ImageBitmap? {
        val key = archivePath ?: packageName
        icons.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val d: Drawable = if (archivePath != null) {
                    @Suppress("DEPRECATION")
                    val pi = pm.getPackageArchiveInfo(archivePath, 0)!!
                    val ai = pi.applicationInfo!!
                    ai.sourceDir = archivePath; ai.publicSourceDir = archivePath
                    ai.loadIcon(pm)
                } else pm.getApplicationIcon(packageName)
                drawableToBitmap(d, sizePx).asImageBitmap().also { icons.put(key, it) }
            }.getOrNull()
        }
    }

    companion object {
        fun drawableToBitmap(d: Drawable, size: Int): Bitmap {
            if (d is BitmapDrawable && d.bitmap != null && d.bitmap.width == size) return d.bitmap
            val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            d.setBounds(0, 0, size, size)
            d.draw(c)
            return b
        }
    }
}
