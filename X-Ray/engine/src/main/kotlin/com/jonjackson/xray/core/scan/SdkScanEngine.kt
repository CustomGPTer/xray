// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.scan

import java.io.File

data class SdkHit(val sdk: SdkSignature, val classes: Int)

data class SdkScan(
    val hits: List<SdkHit>,
    val classCount: Int,
    val dexCount: Int,
    val error: String? = null,
    /** Code files that were too big to read, so weren't checked. */
    val skipped: List<String> = emptyList(),
) {
    /** True only when every code file was read. A score or "no kits found" is only final then. */
    val complete get() = error == null && skipped.isEmpty()
    /** A short reason for an unfinished check, for the screen. */
    val problem get() = error ?: if (skipped.isNotEmpty()) "${skipped.size} code file${if (skipped.size == 1) " was" else "s were"} too big to read" else null

    val ads get() = hits.filter { it.sdk.kind == SdkKind.ADS }
    val trackers get() = hits.filter { it.sdk.kind == SdkKind.TRACKER }
}

/** Pure scanning logic — no Android dependencies so it can be unit tested on the JVM. */
object SdkScanEngine {
    fun scan(apks: List<File>, set: SignatureSet = SdkSignatures.current): SdkScan {
        val counts = HashMap<String, Int>()
        var classes = 0
        var dexes = 0
        var error: String? = null
        val skipped = ArrayList<String>()
        for (apk in apks) {
            try {
                DexClassReader.forEachDex(apk, onSkip = { skipped += "${apk.name}/$it" }) { _, bytes ->
                    dexes++
                    classes += DexClassReader.forEachDefinedClass(bytes) { d ->
                        set.match(d)?.let { counts[it.id] = (counts[it.id] ?: 0) + 1 }
                    }
                }
            } catch (t: Throwable) {
                error = t.message ?: t.javaClass.simpleName
            }
        }
        val hits = counts.mapNotNull { (id, n) -> set.byId[id]?.let { SdkHit(it, n) } }
            .sortedWith(compareBy<SdkHit> { it.sdk.kind }.thenByDescending { it.classes })
        return SdkScan(hits, classes, dexes, error, skipped)
    }
}

