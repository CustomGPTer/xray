// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.links

import android.net.Uri

/** What a pasted or shared link points at. */
sealed interface LinkTarget {
    data class Package(val pkg: String, val store: String) : LinkTarget
    /** The store's link has no package name in it (APKMirror, Uptodown, Aptoide), so search by the app's name instead. */
    data class Name(val words: String, val store: String) : LinkTarget
}

/** Reads app store links on the phone. Nothing is fetched: only the link's own text is read. */
object StoreLinks {
    private val PKG = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")

    fun isPackage(s: String) = PKG.matches(s) && s.length <= 150

    fun read(text: String): LinkTarget? {
        val t = text.trim()
        val url = Regex("(https?|market)://\\S+").find(t)?.value?.trimEnd('.', ',', ')', '"', '\'') ?: return t.takeIf(::isPackage)?.let { LinkTarget.Package(it, "Package name") }
        val u = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val host = (u.host ?: "").lowercase().removePrefix("www.").removePrefix("m.")
        val segs = u.pathSegments.orEmpty()
        u.getQueryParameter("id")?.takeIf(::isPackage)?.let { id ->
            return LinkTarget.Package(id, when {
                url.startsWith("market:") || host.endsWith("play.google.com") -> "Google Play"
                host.contains("galaxy") || host.contains("samsung") -> "Galaxy Store"
                else -> "Link"
            })
        }
        return when {
            host.endsWith("f-droid.org") -> segs.dropWhile { it != "packages" }.getOrNull(1)?.takeIf(::isPackage)?.let { LinkTarget.Package(it, "F-Droid") }
            host.contains("galaxystore.samsung.com") || host.contains("apps.samsung.com") ->
                segs.lastOrNull { isPackage(it) }?.let { LinkTarget.Package(it, "Galaxy Store") }
            host.endsWith("apkpure.com") || host.endsWith("apkpure.net") ->
                segs.firstOrNull(::isPackage)?.let { LinkTarget.Package(it, "APKPure") } ?: segs.firstOrNull()?.let { LinkTarget.Name(words(it), "APKPure") }
            host.endsWith("apkmirror.com") -> segs.getOrNull(2)?.let { LinkTarget.Name(words(it), "APKMirror") }
            host.endsWith("uptodown.com") -> host.substringBefore('.').takeIf { it.isNotBlank() && it != "uptodown" }?.let { LinkTarget.Name(words(it), "Uptodown") }
            host.endsWith("aptoide.com") -> host.substringBefore('.').takeIf { it.isNotBlank() && it != "aptoide" }?.let { LinkTarget.Name(words(it), "Aptoide") }
            else -> segs.firstOrNull(::isPackage)?.let { LinkTarget.Package(it, host) }
        }
    }

    private fun words(slug: String) = slug.replace(Regex("[-_]+"), " ").replace(Regex("\\b(apk|android|app|free|download|mod)\\b", RegexOption.IGNORE_CASE), " ").trim().replace(Regex("\\s+"), " ")
}
