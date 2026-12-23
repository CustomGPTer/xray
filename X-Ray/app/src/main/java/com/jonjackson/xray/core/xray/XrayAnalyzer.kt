// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.xray

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.android.apksig.ApkVerifier
import com.jonjackson.xray.core.apps.AppEntry
import com.jonjackson.xray.core.apps.AppRepository
import com.jonjackson.xray.core.perm.PermDescription
import com.jonjackson.xray.core.perm.PermissionCatalog
import com.jonjackson.xray.core.perm.Risk
import com.jonjackson.xray.core.scan.SdkScan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.ECPublicKey
import java.security.interfaces.RSAPublicKey
import java.util.zip.ZipFile

data class CertInfo(
    val subject: String, val issuer: String, val serial: String,
    val notBefore: Long, val notAfter: Long, val sigAlg: String, val keyAlg: String, val keyBits: Int,
    val sha256: String, val sha1: String, val md5: String,
) {
    val selfSigned get() = subject == issuer
    val isDebugCert get() = subject.contains("Android Debug", true)
}

data class PermEntry(val name: String, val desc: PermDescription, val granted: Boolean?)

enum class ComponentType(val label: String) { ACTIVITY("Screens"), SERVICE("Services"), RECEIVER("Receivers"), PROVIDER("Providers") }

data class ComponentEntry(
    val name: String, val type: ComponentType, val exported: Boolean, val permission: String?, val enabled: Boolean,
    /** Providers only: the permission needed to change their data (permission is the one to read it). */
    val writePermission: String? = null,
) {
    /** Only an active part counts: a disabled one can't be started by anything. */
    val openToOtherApps get() = exported && enabled && (permission == null || (type == ComponentType.PROVIDER && writePermission == null))
    val readOpen get() = exported && enabled && permission == null
    val writeOpen get() = type == ComponentType.PROVIDER && exported && enabled && writePermission == null
    /** How it's open, for the report. */
    val access get() = when { type != ComponentType.PROVIDER -> "open"; readOpen && writeOpen -> "read and write open"; readOpen -> "read open"; writeOpen -> "write open"; else -> "protected" }
}

data class NativeLib(val abi: String, val name: String, val size: Long)

data class SplitInfo(val name: String, val path: String, val size: Long)

data class SecurityFlag(val title: String, val detail: String, val severity: Risk, val passed: Boolean)

data class PartCheck(val name: String, val ok: Boolean)

data class SchemeInfo(
    val v1: Boolean, val v2: Boolean, val v3: Boolean, val v31: Boolean, val v4: Boolean,
    val verified: Boolean, val problems: List<String>,
    /** Each file checked (base first, then split parts). */
    val parts: List<PartCheck> = emptyList(),
)

data class XrayReport(
    val entry: AppEntry,
    val isArchive: Boolean,
    val archivePath: String?,
    val installer: String?,
    val uid: Int?,
    val dataDir: String?,
    val processName: String?,
    val certs: List<CertInfo>,
    val certRotated: Boolean,
    val perms: List<PermEntry>,
    val components: List<ComponentEntry>,
    val nativeLibs: List<NativeLib>,
    val splits: List<SplitInfo>,
    val flags: List<SecurityFlag>,
    val dexCount: Int,
    val compileSdk: Int?,
)

object PrivacyScore {
    typealias Breakdown = com.jonjackson.xray.core.score.PrivacyScoring.Breakdown

    fun inputs(r: XrayReport, scan: SdkScan?) = com.jonjackson.xray.core.score.PrivacyScoring.Inputs(
        highPerms = r.perms.count { it.desc.risk == Risk.HIGH },
        mediumPerms = r.perms.count { it.desc.risk == Risk.MEDIUM },
        ads = scan?.ads?.size ?: 0,
        trackers = scan?.trackers?.size ?: 0,
        openBackground = r.components.count { it.openToOtherApps && it.type != ComponentType.ACTIVITY },
        failedChecks = r.flags.filter { !it.passed }.map { it.title to it.severity },
    )

    fun compute(r: XrayReport, scan: SdkScan?): Breakdown = com.jonjackson.xray.core.score.PrivacyScoring.compute(inputs(r, scan))
}

class XrayAnalyzer(private val ctx: Context, private val repo: AppRepository) {
    private val pm = ctx.packageManager

    @Suppress("DEPRECATION")
    private val flags = PackageManager.GET_PERMISSIONS or PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES or
        PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS or PackageManager.GET_SIGNING_CERTIFICATES or
        PackageManager.MATCH_DISABLED_COMPONENTS

    @Suppress("DEPRECATION")
    suspend fun analyseInstalled(pkg: String): XrayReport = withContext(Dispatchers.IO) {
        val pi = if (Build.VERSION.SDK_INT >= 33) pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flags.toLong()))
        else pm.getPackageInfo(pkg, flags)
        build(pi, repo.toEntry(pi), archive = null)
    }

    /** [path] is the base APK; [splits] are extra split APKs that came with it (e.g. from an .apks bundle). */
    @Suppress("DEPRECATION")
    suspend fun analyseArchive(path: String, splits: List<String> = emptyList()): XrayReport = withContext(Dispatchers.IO) {
        val pi = if (Build.VERSION.SDK_INT >= 33) pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(flags.toLong()))
        else pm.getPackageArchiveInfo(path, flags)
        pi ?: throw IllegalArgumentException("This file isn't a valid APK, or it's damaged.")
        val ai = pi.applicationInfo!!
        ai.sourceDir = path; ai.publicSourceDir = path
        ai.splitSourceDirs = splits.toTypedArray().takeIf { it.isNotEmpty() }
        val label = runCatching { ai.loadLabel(pm).toString() }.getOrNull()
        val entry = repo.toEntry(pi, label).copy(
            firstInstall = File(path).lastModified(), lastUpdate = File(path).lastModified(),
            isSystem = false, isUpdatedSystem = false,
        )
        build(pi, entry, archive = path)
    }

    private fun build(pi: PackageInfo, entry: AppEntry, archive: String?): XrayReport {
        val ai = pi.applicationInfo!!
        val granted = pi.requestedPermissionsFlags
        val perms = pi.requestedPermissions.orEmpty().mapIndexed { i, n ->
            PermEntry(n, PermissionCatalog.describe(n, pm),
                if (archive != null) null else granted?.getOrNull(i)?.let { it and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0 })
        }.sortedWith(compareByDescending<PermEntry> { it.desc.risk.rank }.thenBy { it.desc.title })

        // The enabled state that applies now: the app as a whole, the manifest, and any change made on the phone since.
        val appOn = ai.enabled
        fun on(name: String, manifest: Boolean): Boolean {
            if (!appOn) return false
            if (archive != null) return manifest
            return when (runCatching { pm.getComponentEnabledSetting(android.content.ComponentName(pi.packageName, name)) }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> manifest
                else -> false
            }
        }
        val comps = buildList {
            pi.activities?.forEach { add(ComponentEntry(it.name, ComponentType.ACTIVITY, it.exported, it.permission, on(it.name, it.enabled))) }
            pi.services?.forEach { add(ComponentEntry(it.name, ComponentType.SERVICE, it.exported, it.permission, on(it.name, it.enabled))) }
            pi.receivers?.forEach { add(ComponentEntry(it.name, ComponentType.RECEIVER, it.exported, it.permission, on(it.name, it.enabled))) }
            pi.providers?.forEach { add(ComponentEntry(it.name, ComponentType.PROVIDER, it.exported, it.readPermission, on(it.name, it.enabled), it.writePermission)) }
        }

        val (certs, rotated) = certificates(pi)
        val nativeLibs = mutableListOf<NativeLib>()
        var dexCount = 0
        entry.apkPaths.forEach { p ->
            runCatching {
                ZipFile(p).use { z ->
                    for (e in z.entries()) {
                        val n = e.name
                        if (n.startsWith("lib/") && n.endsWith(".so")) {
                            val parts = n.split('/')
                            if (parts.size >= 3) nativeLibs += NativeLib(parts[1], parts.last(), e.size)
                        } else if (n.matches(Regex("classes\\d*\\.dex"))) dexCount++
                    }
                }
            }
        }
        val splits = entry.apkPaths.mapIndexed { i, p ->
            val f = File(p)
            SplitInfo(if (i == 0) "base" else f.nameWithoutExtension.removePrefix("split_"), p, f.length())
        }

        val installer = if (archive == null) runCatching {
            if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pi.packageName).installingPackageName
            else @Suppress("DEPRECATION") pm.getInstallerPackageName(pi.packageName)
        }.getOrNull()?.let { inst -> runCatching { pm.getApplicationLabel(pm.getApplicationInfo(inst, 0)).toString() }.getOrDefault(inst) }
        else null

        val flags = securityFlags(ai, entry, comps, certs)
        val compileSdk = if (Build.VERSION.SDK_INT >= 31) ai.compileSdkVersion.takeIf { it > 0 } else null

        return XrayReport(
            entry = entry, isArchive = archive != null, archivePath = archive,
            installer = installer, uid = if (archive == null) ai.uid else null,
            dataDir = if (archive == null) ai.dataDir else null, processName = ai.processName,
            certs = certs, certRotated = rotated, perms = perms, components = comps,
            nativeLibs = nativeLibs.sortedWith(compareBy({ it.abi }, { it.name })), splits = splits,
            flags = flags, dexCount = dexCount, compileSdk = compileSdk,
        )
    }

    private fun securityFlags(ai: ApplicationInfo, e: AppEntry, comps: List<ComponentEntry>, certs: List<CertInfo>): List<SecurityFlag> {
        val open = comps.filter { it.openToOtherApps && it.type != ComponentType.ACTIVITY }
        return listOf(
            SecurityFlag("Debug mode", if (e.debuggable) "This app is debuggable — anyone with a USB cable can read its private data." else "Debugging is switched off.", Risk.HIGH, !e.debuggable),
            SecurityFlag("Test-only build", if (ai.flags and ApplicationInfo.FLAG_TEST_ONLY != 0) "Marked as a test build — not meant for everyday use." else "Normal release build.", Risk.MEDIUM, ai.flags and ApplicationInfo.FLAG_TEST_ONLY == 0),
            SecurityFlag("Unencrypted traffic", if (ai.flags and ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC != 0 && e.hasInternet) "Allowed to send data without encryption (http://). Others on the same Wi-Fi could read it." else "Only encrypted connections are allowed by default.", Risk.MEDIUM, !(ai.flags and ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC != 0 && e.hasInternet)),
            SecurityFlag("Backup allowed", if (ai.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0) "The app's data can be copied off the phone with backup tools." else "The app blocks its data from being backed up.", Risk.LOW, ai.flags and ApplicationInfo.FLAG_ALLOW_BACKUP == 0),
            SecurityFlag("Modern Android target", if (e.targetSdk < 30) "Built for Android ${sdkName(e.targetSdk)}, so it skips newer privacy protections." else "Built for Android ${sdkName(e.targetSdk)} — gets current privacy protections.", Risk.MEDIUM, e.targetSdk >= 30),
            SecurityFlag("Open background components", if (open.isEmpty()) "No services, receivers or providers are open to every app." else "${open.size} part${if (open.size == 1) "" else "s"} can be started by any app without permission.", Risk.LOW, open.isEmpty()),
            SecurityFlag("Release signature", when {
                certs.isEmpty() -> "No signature found."
                certs.any { it.isDebugCert } -> "Signed with a debug key — not an official release."
                else -> "Signed with a release key."
            }, Risk.MEDIUM, certs.isNotEmpty() && certs.none { it.isDebugCert }),
        )
    }

    private fun certificates(pi: PackageInfo): Pair<List<CertInfo>, Boolean> {
        val si = pi.signingInfo ?: return emptyList<CertInfo>() to false
        val sigs = if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory
        val cf = CertificateFactory.getInstance("X.509")
        val list = sigs.orEmpty().mapNotNull { s ->
            runCatching {
                val bytes = s.toByteArray()
                val c = cf.generateCertificate(ByteArrayInputStream(bytes)) as X509Certificate
                val bits = when (val k = c.publicKey) { is RSAPublicKey -> k.modulus.bitLength(); is ECPublicKey -> k.params.order.bitLength(); else -> 0 }
                CertInfo(
                    subject = c.subjectX500Principal.name, issuer = c.issuerX500Principal.name,
                    serial = c.serialNumber.toString(16), notBefore = c.notBefore.time, notAfter = c.notAfter.time,
                    sigAlg = c.sigAlgName, keyAlg = c.publicKey.algorithm, keyBits = bits,
                    sha256 = hash("SHA-256", bytes), sha1 = hash("SHA-1", bytes), md5 = hash("MD5", bytes),
                )
            }.getOrNull()
        }
        return list to (!si.hasMultipleSigners() && sigs.orEmpty().size > 1)
    }

    /**
     * Signature scheme check reads the whole files, so it runs only when the user opens that section.
     * Every part of a split app is checked, and all parts must be signed by the same key.
     */
    suspend fun schemes(apkPaths: List<String>): SchemeInfo = withContext(Dispatchers.IO) {
        val results = apkPaths.map { p -> p to runCatching { ApkVerifier.Builder(File(p)).setMinCheckedPlatformVersion(24).build().verify() }.getOrNull() }
        val base = results.first().second
        val signer = { r: ApkVerifier.Result? -> r?.signerCertificates?.firstOrNull()?.encoded?.let { hash("SHA-256", it) } }
        val baseSigner = signer(base)
        val problems = ArrayList<String>()
        val parts = results.map { (p, r) ->
            val name = File(p).name
            val ok = r != null && r.isVerified
            val same = signer(r) == baseSigner && baseSigner != null
            if (r == null) problems += "$name couldn't be read"
            else if (!r.isVerified) problems += "$name: " + (r.errors.firstOrNull()?.toString() ?: "signature check failed")
            else if (!same) problems += "$name is signed by a different key"
            PartCheck(name, ok && same)
        }
        val idsig = File("${apkPaths.first()}.idsig").exists()
        SchemeInfo(
            v1 = base?.isVerifiedUsingV1Scheme == true, v2 = base?.isVerifiedUsingV2Scheme == true, v3 = base?.isVerifiedUsingV3Scheme == true,
            v31 = base?.isVerifiedUsingV31Scheme == true, v4 = base?.isVerifiedUsingV4Scheme == true || idsig,
            verified = parts.all { it.ok }, problems = problems.take(6), parts = parts,
        )
    }

    companion object {
        fun hash(alg: String, b: ByteArray): String =
            MessageDigest.getInstance(alg).digest(b).joinToString(":") { "%02X".format(it) }

        fun sdkName(api: Int): String = when (api) {
            in 0..20 -> "4.x (API $api)"; 21, 22 -> "5 (API $api)"; 23 -> "6 (API 23)"; 24, 25 -> "7 (API $api)"
            26, 27 -> "8 (API $api)"; 28 -> "9 (API 28)"; 29 -> "10 (API 29)"; 30 -> "11 (API 30)"
            31, 32 -> "12 (API $api)"; 33 -> "13 (API 33)"; 34 -> "14 (API 34)"; 35 -> "15 (API 35)"
            36 -> "16 (API 36)"; 37 -> "17 (API 37)"; else -> "API $api"
        }
        fun sdkShort(api: Int): String = when (api) {
            21, 22 -> "5"; 23 -> "6"; 24, 25 -> "7"; 26, 27 -> "8"; 28 -> "9"; 29 -> "10"; 30 -> "11"
            31, 32 -> "12"; 33 -> "13"; 34 -> "14"; 35 -> "15"; 36 -> "16"; 37 -> "17"; else -> "API $api"
        }
    }
}
