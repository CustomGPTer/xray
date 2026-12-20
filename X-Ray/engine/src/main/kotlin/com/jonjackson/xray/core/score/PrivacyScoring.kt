// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.score

import com.jonjackson.xray.core.perm.Risk

/**
 * The one scoring formula, the same sum TorusApps.com uses, so an app gets the same score everywhere.
 * Pure Kotlin: the daily pack builder runs exactly this code.
 */
object PrivacyScoring {
    data class Inputs(
        val highPerms: Int,
        val mediumPerms: Int,
        val ads: Int,
        val trackers: Int,
        val openBackground: Int,
        /** Security checks that failed, with their severity (only MEDIUM and HIGH cost points). */
        val failedChecks: List<Pair<String, Risk>> = emptyList(),
    )

    data class Breakdown(val score: Int, val lines: List<Pair<String, Int>>) {
        val grade get() = grade(score)
    }

    fun grade(score: Int) = when { score >= 90 -> "Excellent"; score >= 70 -> "Good"; score >= 50 -> "Fair"; else -> "Poor" }

    private fun s(n: Int) = if (n == 1) "" else "s"

    /** Points off for each failed security check, by its title. Checks not listed cost nothing. */
    val checkPoints = mapOf(
        "Debug mode" to 15,
        "Test-only build" to 10,
        "Release signature" to 10,
        "Unencrypted traffic" to 5,
    )

    /**
     * The TorusApps.com sum: advertising kit 10 each, tracker 8 each, high-risk permission 6 each,
     * medium-risk permission 3 each, open background part 2 each (counted up to 10 parts),
     * unencrypted traffic 5, debug mode 15, test-only build 10, debug signature 10.
     */
    fun compute(i: Inputs): Breakdown {
        val lines = mutableListOf<Pair<String, Int>>()
        if (i.ads > 0) lines += "${i.ads} advertising kit${s(i.ads)}" to -10 * i.ads
        if (i.trackers > 0) lines += "${i.trackers} tracker${s(i.trackers)}" to -8 * i.trackers
        if (i.highPerms > 0) lines += "${i.highPerms} high-risk permission${s(i.highPerms)}" to -6 * i.highPerms
        if (i.mediumPerms > 0) lines += "${i.mediumPerms} medium-risk permission${s(i.mediumPerms)}" to -3 * i.mediumPerms
        if (i.openBackground > 0) lines += "${i.openBackground} unprotected background component${s(i.openBackground)}" to -2 * minOf(i.openBackground, 10)
        i.failedChecks.forEach { (t, _) -> checkPoints[t]?.let { lines += t to -it } }
        return Breakdown((100 + lines.sumOf { it.second }).coerceIn(0, 100), lines)
    }

    /** Score from a permission list alone (catalogue entries that only have the manifest). */
    fun permCounts(perms: Collection<String>): Pair<Int, Int> {
        val risks = perms.mapNotNull { com.jonjackson.xray.core.perm.PermissionTable.lookup(it)?.risk }
        return risks.count { it == Risk.HIGH } to risks.count { it == Risk.MEDIUM }
    }
}
