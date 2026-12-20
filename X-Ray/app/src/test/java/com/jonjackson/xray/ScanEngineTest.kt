// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray

import com.jonjackson.xray.core.scan.DexClassReader
import com.jonjackson.xray.core.scan.SdkScanEngine
import com.jonjackson.xray.core.scan.SdkSignatures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ScanEngineTest {
    private val fixture = File(javaClass.classLoader!!.getResource("fixture.apk")!!.toURI())

    @Test fun readsEveryDefinedClassIncludingUnicodeNames() {
        val names = mutableListOf<String>()
        DexClassReader.forEachDex(fixture) { _, b -> DexClassReader.forEachDefinedClass(b) { names += it } }
        assertEquals(7, names.size)
        assertTrue(names.toString(), "Lcom/example/app/CaféHelper;" in names)
        assertTrue("Lcom/applovin/sdk/AppLovinSdk;" in names)
    }

    @Test fun findsAdsAndTrackersButNotPlainAppCode() {
        val r = SdkScanEngine.scan(listOf(fixture))
        assertNull(r.error)
        assertEquals(1, r.dexCount)
        assertEquals(7, r.classCount)
        val ids = r.hits.associate { it.sdk.id to it.classes }
        assertEquals(2, ids["applovin"])
        assertEquals(1, ids["admob"])
        assertEquals(1, ids["firebase_analytics"])
        // The advertising-ID client is a tracker, not AdMob.
        assertEquals(1, ids["gaid"])
        assertEquals(setOf("applovin", "admob"), r.ads.map { it.sdk.id }.toSet())
        assertEquals(setOf("firebase_analytics", "gaid"), r.trackers.map { it.sdk.id }.toSet())
    }

    @Test fun signatureMatching() {
        assertEquals("unity_ads", SdkSignatures.match("Lcom/unity3d/ads/UnityAds;")?.id)
        assertEquals("meta_an", SdkSignatures.match("Lcom/facebook/ads/AdView;")?.id)
        assertEquals("fb_analytics", SdkSignatures.match("Lcom/facebook/appevents/AppEventsLogger;")?.id)
        assertNull(SdkSignatures.match("Lcom/facebook/katana/Main;"))
        assertNull(SdkSignatures.match("Lcom/google/android/gms/common/api/Api;"))
        assertNull(SdkSignatures.match("La;"))
        assertNull(SdkSignatures.match("Lcom;"))
    }

    @Test fun signatureListIsSane() {
        val ids = SdkSignatures.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        SdkSignatures.all.forEach { s ->
            s.prefixes.forEach { p -> assertTrue("$p must start with L and have two segments", p.startsWith("L") && p.count { it == '/' } >= 2) }
        }
        assertTrue(SdkSignatures.all.count { it.kind.name == "ADS" } >= 40)
    }

    @Test fun garbageIsIgnored() {
        assertEquals(0, DexClassReader.forEachDefinedClass(ByteArray(200)) {})
        val tmp = File.createTempFile("bad", ".apk"); tmp.writeText("not a zip")
        val r = SdkScanEngine.scan(listOf(tmp))
        assertTrue(r.error != null)
    }
}
