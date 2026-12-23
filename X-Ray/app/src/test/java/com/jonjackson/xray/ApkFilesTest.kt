// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray

import androidx.test.core.app.ApplicationProvider
import com.jonjackson.xray.core.files.ApkFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ApkFilesTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<XrayApp>()
    private val fixture = File(javaClass.classLoader!!.getResource("fixture.apk")!!.toURI())

    private fun bundle(name: String, entries: Map<String, File>): File {
        val f = File.createTempFile("bundle", name)
        ZipOutputStream(f.outputStream()).use { z -> entries.forEach { (n, src) -> z.putNextEntry(ZipEntry(n)); src.inputStream().use { it.copyTo(z) }; z.closeEntry() } }
        return f
    }

    @Test fun plainApk() {
        val dir = File(ctx.filesDir, "t1").apply { mkdirs() }
        val raw = File(dir, "source.bin"); fixture.copyTo(raw, true)
        val r = ApkFiles(ctx).importFile(raw, "app.apk", "t1", dir)
        assertEquals("APK", r.format); assertTrue(File(r.basePath).exists()); assertEquals(0, r.splitPaths.size)
    }

    @Test fun apksBundlePicksBaseAndSplits() {
        val dir = File(ctx.filesDir, "t2").apply { mkdirs() }
        val raw = File(dir, "source.bin")
        bundle(".apks", mapOf("split_config.arm64_v8a.apk" to fixture, "base.apk" to fixture, "split_config.en.apk" to fixture, "toc.pb" to fixture)).copyTo(raw, true)
        val r = ApkFiles(ctx).importFile(raw, "thing.apks", "t2", dir)
        assertEquals("APKS", r.format)
        assertEquals("base.apk", File(r.basePath).name)
        assertEquals(2, r.splitPaths.size)
    }

    @Test fun xapkWithPackageNamedBase() {
        val dir = File(ctx.filesDir, "t3").apply { mkdirs() }
        val raw = File(dir, "source.bin")
        bundle(".xapk", mapOf("com.example.app.apk" to fixture, "config.xxhdpi.apk" to fixture, "manifest.json" to fixture)).copyTo(raw, true)
        val r = ApkFiles(ctx).importFile(raw, "Example.xapk", "t3", dir)
        assertEquals("XAPK", r.format)
        assertEquals("com.example.app.apk", File(r.basePath).name)
    }

    @Test(expected = IllegalArgumentException::class) fun rejectsNonZip() {
        val dir = File(ctx.filesDir, "t4").apply { mkdirs() }
        val raw = File(dir, "source.bin"); raw.writeText("hello")
        ApkFiles(ctx).importFile(raw, "x.apk", "t4", dir)
    }

    @Test fun repeatedNamesKeepEveryPart() {
        val dir = File(ctx.filesDir, "t5").apply { mkdirs() }
        val raw = File(dir, "source.bin")
        bundle(".apks", mapOf("base.apk" to fixture, "splits/a/config.en.apk" to fixture, "splits/b/config.en.apk" to fixture)).copyTo(raw, true)
        val r = ApkFiles(ctx).importFile(raw, "dup.apks", "t5", dir)
        assertEquals(2, r.splitPaths.size)
        assertEquals(2, r.splitPaths.map { File(it).name }.toSet().size)
        assertTrue(r.splitPaths.all { File(it).exists() })
        assertEquals(fixture.length() * 3, r.sizeBytes)
    }

    @Test(expected = IllegalArgumentException::class) fun refusesTwoBases() {
        val dir = File(ctx.filesDir, "t6").apply { mkdirs() }
        val raw = File(dir, "source.bin")
        bundle(".apks", mapOf("one/base.apk" to fixture, "two/base.apk" to fixture)).copyTo(raw, true)
        ApkFiles(ctx).importFile(raw, "two.apks", "t6", dir)
    }

    @Test fun readableLabelsInLightMode() {
        // The light theme's green and amber at 13% tint, as the audit measured, now reach 4.5 to 1.
        val bg = androidx.compose.ui.graphics.Color(0xFFEFF2F9)
        for (c in listOf(androidx.compose.ui.graphics.Color(0xFF0E9F6E), androidx.compose.ui.graphics.Color(0xFFC77A00), androidx.compose.ui.graphics.Color(0xFF00A88E))) {
            val behind = c.copy(alpha = 0.13f).compositeOver(bg)
            val ink = com.jonjackson.xray.ui.components.readableOn(c, behind)
            val la = ink.luminance() + 0.05f; val lb = behind.luminance() + 0.05f
            assertTrue("contrast ${maxOf(la, lb) / minOf(la, lb)}", maxOf(la, lb) / minOf(la, lb) >= 4.5f)
        }
    }
}
