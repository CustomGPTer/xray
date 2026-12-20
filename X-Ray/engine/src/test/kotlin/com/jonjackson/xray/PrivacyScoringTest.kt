// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray

import com.jonjackson.xray.core.perm.Risk
import com.jonjackson.xray.core.scan.SdkBrands
import com.jonjackson.xray.core.scan.SdkSignatures
import com.jonjackson.xray.core.scan.SdkSignature
import com.jonjackson.xray.core.scan.SdkKind
import com.jonjackson.xray.core.scan.SdkCategory
import com.jonjackson.xray.core.score.PrivacyScoring
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class PrivacyScoringTest {
    @After fun reset() = SdkSignatures.reset()

    /** The TorusApps.com sum: 3 high, 4 medium, 1 ad kit, 1 tracker, 1 open part = 100 - 10 - 8 - 18 - 12 - 2 = 50 / Fair. */
    @Test fun matchesTorusAppsCom() {
        val b = PrivacyScoring.compute(PrivacyScoring.Inputs(3, 4, 1, 1, 1))
        assertEquals(50, b.score)
        assertEquals("Fair", b.grade)
        assertEquals(listOf(-10, -8, -18, -12, -2), b.lines.map { it.second })
    }

    @Test fun noCapsOnKitsAndTrackers() {
        val b = PrivacyScoring.compute(PrivacyScoring.Inputs(0, 0, 4, 3, 0))
        assertEquals(100 - 40 - 24, b.score)
    }

    @Test fun openPartsCountUpToTen() =
        assertEquals(80, PrivacyScoring.compute(PrivacyScoring.Inputs(0, 0, 0, 0, 14)).score)

    @Test fun securityChecksCostTheirOwnPoints() {
        val b = PrivacyScoring.compute(PrivacyScoring.Inputs(0, 0, 0, 0, 0, listOf("Debug mode" to Risk.HIGH, "Backup allowed" to Risk.LOW, "Unencrypted traffic" to Risk.MEDIUM, "Modern Android target" to Risk.MEDIUM)))
        assertEquals(80, b.score)
    }

    @Test fun gradesMatchTheWebsite() {
        assertEquals("Excellent", PrivacyScoring.grade(90)); assertEquals("Good", PrivacyScoring.grade(89))
        assertEquals("Fair", PrivacyScoring.grade(50)); assertEquals("Poor", PrivacyScoring.grade(49)); assertEquals("Poor", PrivacyScoring.grade(0))
    }

    @Test fun permissionsUseTheWebsiteTable() {
        assertEquals(Risk.MEDIUM, com.jonjackson.xray.core.perm.PermissionTable.lookup("android.permission.QUERY_ALL_PACKAGES")?.risk)
        assertEquals(Risk.MEDIUM, com.jonjackson.xray.core.perm.PermissionTable.lookup("android.permission.READ_PHONE_STATE")?.risk)
        assertEquals(Risk.HIGH, com.jonjackson.xray.core.perm.PermissionTable.lookup("android.permission.REQUEST_INSTALL_PACKAGES")?.risk)
    }

    @Test fun cleanAppScores100() = assertEquals(100, PrivacyScoring.compute(PrivacyScoring.Inputs(0, 0, 0, 0, 0)).score)

    @Test fun packSignaturesAddToBuiltIn() {
        val before = SdkSignatures.all.size
        SdkSignatures.use("pack-1", listOf(
            SdkSignature("x_new", "New Kit", SdkKind.TRACKER, SdkCategory.ANALYTICS, listOf("Lcom/newkit/"), "Test."),
            SdkSignature("admob", "Imposter", SdkKind.TRACKER, SdkCategory.ANALYTICS, listOf("Lcom/imposter/"), "Must not replace AdMob."),
        ))
        assertEquals(before + 1, SdkSignatures.all.size)
        assertEquals("x_new", SdkSignatures.match("Lcom/newkit/sub/Foo;")?.id)
        assertEquals("Google AdMob / Ad Manager", SdkSignatures.byId["admob"]?.name)
        assertEquals("pack-1", SdkSignatures.version)
    }

    @Test fun everyBuiltInKitHasABrand() {
        SdkSignatures.builtIn.forEach { assertNotNull(it.id, SdkBrands.all()[it.id]) }
        assertEquals("A", SdkBrands.of(SdkSignatures.byId["appsflyer"]!!).initials)
        assertEquals("NR", SdkBrands.of(SdkSignatures.byId["newrelic"]!!).initials)
    }

    @Test fun longestPrefixWins() {
        SdkSignatures.use("pack-2", listOf(SdkSignature("x_ga", "Inner", SdkKind.TRACKER, SdkCategory.ANALYTICS, listOf("Lcom/google/android/gms/ads/identifier/"), "")))
        assertEquals("gaid", SdkSignatures.match("Lcom/google/android/gms/ads/identifier/AdvertisingIdClient;")?.id)
    }
}
