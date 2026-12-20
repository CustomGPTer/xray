// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.packer

import com.jonjackson.xray.core.perm.PermissionTable
import com.jonjackson.xray.core.perm.Risk
import com.jonjackson.xray.core.scan.SdkBrands
import com.jonjackson.xray.core.scan.SdkCategory
import com.jonjackson.xray.core.scan.SdkKind
import com.jonjackson.xray.core.scan.SdkScanEngine
import com.jonjackson.xray.core.scan.SdkSignature
import com.jonjackson.xray.core.scan.SdkSignatures
import com.jonjackson.xray.core.score.PrivacyScoring
import org.json.JSONArray
import org.json.JSONObject
import org.w3c.dom.Element
import java.io.File
import java.net.URI
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.system.exitProcess

/**
 * The daily pack job's tool. It runs the same Kotlin code as the app, so a pack score is worked out
 * exactly the way the phone works it out.
 *
 *   sigs  <exodus_trackers.json> <out.json>                 kits from Exodus Privacy's public list
 *   scan  <sigs.json> <manifest.xml> <apk> [<split.apk>...] one app's kits, permissions and checks
 *   score <in.json> <out.json>                              scores for many apps at once
 */
fun main(args: Array<String>) {
    when (args.firstOrNull()) {
        "sigs" -> File(args[2]).writeText(Sigs.fromExodus(JSONObject(File(args[1]).readText())).toString())
        "scan" -> {
            Sigs.load(JSONObject(File(args[1]).readText()))
            println(Scan.run(File(args[2]).readText(), args.drop(3).map(::File)).toString())
        }
        "score" -> File(args[2]).writeText(Score.many(JSONArray(File(args[1]).readText())).toString())
        else -> { System.err.println("usage: sigs | scan | score"); exitProcess(2) }
    }
}

object Sigs {
    private fun category(cats: List<String>): SdkCategory = when {
        "Advertisement" in cats -> SdkCategory.AD_NETWORK
        "Crash reporting" in cats -> SdkCategory.CRASH
        "Location" in cats -> SdkCategory.LOCATION
        "Identification" in cats -> SdkCategory.IDENTIFICATION
        "Profiling" in cats -> SdkCategory.PROFILING
        else -> SdkCategory.ANALYTICS
    }

    private fun about(cats: List<String>): String = when {
        "Advertisement" in cats -> "Shows adverts and reports which ones you see."
        "Location" in cats -> "Collects where you are."
        "Profiling" in cats -> "Builds a profile of you for marketing."
        "Identification" in cats -> "Recognises you or your phone across apps."
        "Crash reporting" in cats -> "Sends crash reports with details of your phone."
        else -> "Records how you use the app and reports it."
    }

    fun toPrefix(p: String): String = "L" + p.trim().replace('.', '/')

    private fun host(url: String): String = runCatching { URI(url.trim()).host?.removePrefix("www.")?.lowercase() ?: "" }.getOrDefault("")

    /** Kits from Exodus's public tracker list. Ones that match a built-in kit just add their class names to it. */
    fun fromExodus(root: JSONObject): JSONObject {
        val trackers = root.getJSONObject("trackers")
        val extra = JSONArray(); val map = JSONObject(); val brands = JSONObject()
        for (k in trackers.keys().asSequence().sortedBy { it.toInt() }) {
            val t = trackers.getJSONObject(k)
            val prefixes = t.optString("code_signature").split('|').map { it.trim() }.filter { it.length > 3 }.map(::toPrefix)
            if (prefixes.isEmpty()) continue
            val cats = t.optJSONArray("categories")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
            val builtin = SdkSignatures.builtIn.firstOrNull { b -> b.prefixes.any { bp -> prefixes.any { p -> p.startsWith(bp) || bp.startsWith(p) } } }
            val id = builtin?.id ?: "ex_$k"
            map.put(k, id)
            val name = t.getString("name").trim()
            extra.put(JSONObject().put("id", id).put("name", builtin?.name ?: name)
                .put("kind", if (builtin != null) builtin.kind.name else if ("Advertisement" in cats) SdkKind.ADS.name else SdkKind.TRACKER.name)
                .put("cat", (builtin?.category ?: category(cats)).name)
                .put("prefixes", JSONArray(prefixes))
                .put("about", builtin?.about ?: (about(cats) + " Listed by Exodus Privacy."))
                .put("exodus", k.toInt()))
            if (builtin == null) {
                val fb = SdkBrands.fallback(name)
                brands.put(id, JSONObject().put("company", name.substringBefore(" (").trim()).put("domain", host(t.optString("website"))).put("colour", fb.colour))
            }
        }
        val builtinBrands = JSONObject(); val builtinKinds = JSONObject()
        SdkSignatures.builtIn.forEach { s ->
            val b = SdkBrands.of(s)
            builtinBrands.put(s.id, JSONObject().put("company", b.company).put("domain", b.domain).put("colour", b.colour))
            builtinKinds.put(s.id, s.kind.name)
        }
        return JSONObject().put("version", "exodus-" + Integer.toHexString(extra.toString().hashCode()))
            .put("extra", extra).put("brands", brands).put("builtinBrands", builtinBrands).put("builtinKinds", builtinKinds).put("exodusMap", map)
    }

    fun parse(o: JSONObject): List<SdkSignature> {
        val a = o.getJSONArray("extra")
        return (0 until a.length()).map { i ->
            val e = a.getJSONObject(i)
            SdkSignature(e.getString("id"), e.getString("name"), SdkKind.valueOf(e.getString("kind")), SdkCategory.valueOf(e.getString("cat")),
                e.getJSONArray("prefixes").let { p -> (0 until p.length()).map { p.getString(it) } }, e.getString("about"))
        }
    }

    fun load(o: JSONObject) = SdkSignatures.use(o.getString("version"), parse(o))
}

/** One APK, scanned the way the phone scans it. The manifest comes from apkanalyzer as plain XML. */
object Scan {
    private const val NS = "android:"

    fun run(manifestXml: String, apks: List<File>): JSONObject {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(manifestXml.byteInputStream())
        val m = doc.documentElement
        fun Element.a(n: String): String? = getAttribute(NS + n).takeIf { it.isNotEmpty() }
        val sdk = (m.getElementsByTagName("uses-sdk").item(0) as? Element)
        val target = sdk?.a("targetSdkVersion")?.toIntOrNull() ?: sdk?.a("minSdkVersion")?.toIntOrNull() ?: 1
        val minSdk = sdk?.a("minSdkVersion")?.toIntOrNull() ?: 1
        val perms = buildSet {
            for (tag in listOf("uses-permission", "uses-permission-sdk-23")) {
                val l = m.getElementsByTagName(tag)
                for (i in 0 until l.length) (l.item(i) as Element).a("name")?.let(::add)
            }
        }.toList().sorted()
        val app = m.getElementsByTagName("application").item(0) as? Element
        var open = 0
        for (tag in listOf("service", "receiver", "provider")) {
            val l = m.getElementsByTagName(tag)
            for (i in 0 until l.length) {
                val c = l.item(i) as Element
                val hasFilter = c.getElementsByTagName("intent-filter").length > 0
                val exported = c.a("exported")?.toBoolean() ?: when (tag) { "provider" -> target < 17; else -> hasFilter }
                val perm = c.a("permission") ?: if (tag == "provider") (c.a("readPermission") ?: c.a("writePermission")) else null
                if (c.a("enabled") != "false" && exported && perm == null) open++
            }
        }
        val debuggable = app?.a("debuggable") == "true"
        val testOnly = app?.a("testOnly") == "true"
        val internet = "android.permission.INTERNET" in perms
        val cleartext = (app?.a("usesCleartextTraffic")?.toBoolean() ?: (target < 28)) && internet
        val failed = buildList {
            if (debuggable) add("Debug mode" to Risk.HIGH)
            if (testOnly) add("Test-only build" to Risk.MEDIUM)
            if (cleartext) add("Unencrypted traffic" to Risk.MEDIUM)
            if (target < 30) add("Modern Android target" to Risk.MEDIUM)
        }
        val scan = SdkScanEngine.scan(apks)
        return JSONObject()
            .put("pkg", m.getAttribute("package")).put("ver", m.a("versionName") ?: "").put("vc", m.a("versionCode")?.toLongOrNull() ?: 0)
            .put("target", target).put("min", minSdk).put("perms", JSONArray(perms)).put("open", open)
            .put("failed", JSONArray(failed.map { JSONArray().put(it.first).put(it.second.name) }))
            .put("hits", JSONArray(scan.hits.map { JSONArray().put(it.sdk.id).put(it.classes) }))
            .put("classes", scan.classCount).put("dex", scan.dexCount).put("sigs", SdkSignatures.version)
            .apply { scan.error?.let { put("error", it) } }
    }
}

/** The shared formula over many catalogue entries. */
object Score {
    fun one(e: JSONObject): JSONObject {
        val perms = e.optJSONArray("perms")?.let { a -> (0 until a.length()).map { a.getString(it).let { p -> if ('.' in p) p else "android.permission.$p" } } } ?: emptyList()
        val (high, med) = PrivacyScoring.permCounts(perms)
        val failed = e.optJSONArray("failed")?.let { a -> (0 until a.length()).map { a.getJSONArray(it).let { f -> f.getString(0) to Risk.valueOf(f.getString(1)) } } } ?: emptyList()
        val b = PrivacyScoring.compute(PrivacyScoring.Inputs(high, med, e.optInt("ads"), e.optInt("trk"), e.optInt("open"), failed))
        return JSONObject().put("key", e.opt("key")).put("score", b.score).put("grade", b.grade)
            .put("lines", JSONArray(b.lines.map { JSONArray().put(it.first).put(it.second) }))
            .put("high", high).put("medium", med)
    }

    fun many(a: JSONArray): JSONArray = JSONArray((0 until a.length()).map { one(a.getJSONObject(it)) })
}

/** Plain-English risk for every permission the pack mentions, so the phone needn't look up apps it doesn't have. */
fun permRisk(p: String): Risk? = PermissionTable.lookup(p)?.risk
