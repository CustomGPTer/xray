// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray

import androidx.test.core.app.ApplicationProvider
import com.jonjackson.xray.core.links.LinkTarget
import com.jonjackson.xray.core.links.StoreLinks
import com.jonjackson.xray.core.pack.Catalogue
import com.jonjackson.xray.core.pack.PackVerifier
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.zip.GZIPOutputStream

/** A small signed pack written into the app's storage, exactly as the phone keeps a real one. */
object TestPack {
    private val kp = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
    private fun gz(s: String) = ByteArrayOutputStream().also { GZIPOutputStream(it).use { g -> g.write(s.toByteArray()) } }.toByteArray()
    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    val entries = listOf(
        """{"p":"com.miniclip.eightballpool","n":"8 Ball Pool","d":"Miniclip.com","c":"Sports","i":1000000000,"r":117,"st":["play"],"v":"56.35.0","src":"exodus","at":"2026-11-20","cv":"56.35.0","s":19,"l":[["3 high-risk permissions",-18],["4 medium-risk permissions",-12],["14 advertising SDKs",-24],["9 trackers",-25],["1 unprotected background component",-2]],"pm":["ACCESS_FINE_LOCATION","CAMERA","RECORD_AUDIO","INTERNET","ACCESS_NETWORK_STATE","AD_ID"],"ad":[["admob",0],["ironsource",0],["mintegral",0],["pangle",0],["applovin",0],["unity_ads",0]],"tk":[["appsflyer",0],["firebase_analytics",0],["crashlytics",0],["fb_analytics",0],["tiktok_sdk",0]],"ds":{"shared":[],"collected":["Personal info","App activity","Device or other IDs"],"enc":true,"del":false}}""",
        """{"p":"com.whatsapp","n":"WhatsApp","d":"WhatsApp LLC","c":"Communication","i":10000000000,"r":4,"st":["play"],"v":"2.26.46","src":"exodus","at":"2026-11-25","cv":"2.26.46.79","s":52,"l":[["10 high-risk permissions",-36],["10 medium-risk permissions",-12]],"pm":["ACCESS_FINE_LOCATION","CAMERA","RECORD_AUDIO","READ_CONTACTS"],"ad":[],"tk":[]}""",
        """{"p":"org.thoughtcrime.securesms","n":"Signal Private Messenger","d":"Signal Foundation","c":"Communication","i":100000000,"r":464,"st":["play"],"v":"8.37.3","src":"own","at":"2026-11-28","cv":"8.37.3","s":76,"l":[["4 high-risk permissions",-24]],"pm":["CAMERA","RECORD_AUDIO","READ_CONTACTS","ACCESS_FINE_LOCATION"],"ad":[],"tk":[],"ds":{"shared":[],"collected":["Personal info"],"enc":true,"del":true}}""",
        """{"p":"org.fdroid.fdroid","n":"F-Droid","d":"F-Droid","c":"App Store & Updater","i":0,"r":null,"st":["fdroid"],"v":"2.0.3","sm":"The app store that respects freedom and privacy","src":"fdroid","at":"2026-11-28","cv":"2.0.3","s":70,"l":[["3 high-risk permissions",-18],["7 medium-risk permissions",-12]],"pm":["INTERNET"],"ad":[],"tk":[],"fv":1020350}""",
        """{"p":"com.zhiliaoapp.musically","n":"TikTok","d":"TikTok Pte. Ltd.","c":"Social","i":1000000000,"r":12,"st":["play"],"v":"VARY"}""",
    ).map { JSONObject(it) }

    fun install(dir: File) {
        PackVerifier.testKey = kp.public
        dir.deleteRecursively(); dir.mkdirs()
        val files = JSONArray(); val shards = JSONArray()
        fun put(sub: String, b: ByteArray): JSONObject {
            val name = "$sub/${sha(b)}.bin"; File(dir, name).apply { parentFile!!.mkdirs(); writeBytes(b) }
            return JSONObject().put("file", name).put("sha256", sha(b)).put("size", b.size)
        }
        val byB = entries.groupBy { Catalogue.bucketOf(it.getString("p")) }
        for ((b, list) in byB) shards.put(put("c", gz(JSONArray(list).toString())).put("b", b).put("n", list.size))
        val names = JSONArray(entries.sortedByDescending { it.optLong("i") }.map { e ->
            JSONArray().put(e.getString("p")).put(e.getString("n")).put(e.getString("d")).put(if (e.has("s")) e.getInt("s") else -1).put(e.optLong("i"))
                .put(Catalogue.bucketOf(e.getString("p"))).put(e.optString("c")).put(if (e.getJSONArray("st").toString().contains("fdroid")) 1 else 0)
        })
        val idx = JSONObject().put("v", 1).put("generated", "2026-11-28T11:13:43.708Z").put("date", "2026-11-28").put("count", entries.size).put("scored", 4)
            .put("buckets", 64).put("shards", shards).put("icons", JSONArray()).put("names", put("n", gz(names.toString())))
        val bytes = idx.toString().toByteArray()
        val sig = Signature.getInstance("SHA256withECDSAinP1363Format").run { initSign(kp.private); update(bytes); sign() }
        File(dir, "index.json").writeBytes(bytes); File(dir, "index.sig").writeText(Base64.getEncoder().encodeToString(sig))
        @Suppress("unused") val k = files
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Stage3Test {
    private val app get() = ApplicationProvider.getApplicationContext<XrayApp>()

    @After fun tidy() { PackVerifier.testKey = null }

    @Test fun readsEveryStoresLinks() {
        fun pkg(s: String) = (StoreLinks.read(s) as? LinkTarget.Package)?.pkg
        assertEquals("com.whatsapp", pkg("https://play.google.com/store/apps/details?id=com.whatsapp&hl=en_GB"))
        assertEquals("com.whatsapp", pkg("Check this out https://play.google.com/store/apps/details?id=com.whatsapp"))
        assertEquals("com.whatsapp", pkg("market://details?id=com.whatsapp"))
        assertEquals("org.fdroid.fdroid", pkg("https://f-droid.org/en/packages/org.fdroid.fdroid/"))
        assertEquals("org.fdroid.fdroid", pkg("https://f-droid.org/packages/org.fdroid.fdroid"))
        assertEquals("com.miniclip.eightballpool", pkg("https://apkpure.com/8-ball-pool/com.miniclip.eightballpool"))
        assertEquals("com.miniclip.eightballpool", pkg("https://apkpure.com/8-ball-pool/com.miniclip.eightballpool/download"))
        assertEquals("com.sec.android.app.popupcalculator", pkg("https://galaxystore.samsung.com/detail/com.sec.android.app.popupcalculator"))
        assertEquals("com.whatsapp", pkg("com.whatsapp"))
        val m = StoreLinks.read("https://www.apkmirror.com/apk/whatsapp-inc/whatsapp/whatsapp-2-26-46-79-release/") as LinkTarget.Name
        assertEquals("whatsapp", m.words)
        val u = StoreLinks.read("https://whatsapp-messenger.en.uptodown.com/android") as LinkTarget.Name
        assertEquals("whatsapp messenger", u.words)
        assertNull(StoreLinks.read("hello there"))
    }

    @Test fun bucketsMatchTheServer() {
        // Worked out with Python on the server side: int(sha256(p)[:4], 16) % 64
        assertEquals(33, Catalogue.bucketOf("com.whatsapp"))
    }

    @Test fun readsAndSearchesASignedPack() = runBlocking {
        TestPack.install(app.pack.dir)
        assertNotNull(app.pack.index())
        val names = app.catalogue.names()
        assertEquals(5, names.size)
        assertEquals("com.whatsapp", app.catalogue.search("whats").first().pkg)
        assertEquals("org.thoughtcrime.securesms", app.catalogue.search("signal").first().pkg)
        val e = app.catalogue.entry("com.miniclip.eightballpool")!!
        assertEquals(19, e.score); assertEquals("exodus", e.source); assertEquals(6, e.ads.size)
        assertTrue(e.dataSafety!!.shared.isEmpty())
        assertEquals(1020350L, app.catalogue.entry("org.fdroid.fdroid")!!.fdroidVersionCode)
        assertNull(app.catalogue.entry("com.zhiliaoapp.musically")!!.score)
        val alts = app.catalogue.alternatives("com.whatsapp", "Communication", 52)
        assertEquals("org.thoughtcrime.securesms", alts.first().pkg)
    }

    @Test fun refusesAPackSignedBySomeoneElse() {
        TestPack.install(app.pack.dir)
        PackVerifier.testKey = null
        assertNull(app.pack.index())
    }
}
