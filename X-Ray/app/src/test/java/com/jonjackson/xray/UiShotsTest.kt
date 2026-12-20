// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.jonjackson.xray.core.apps.AppEntry
import com.jonjackson.xray.core.perm.PermissionCatalog
import com.jonjackson.xray.core.scan.SdkHit
import com.jonjackson.xray.core.scan.SdkScan
import com.jonjackson.xray.core.scan.SdkSignatures
import com.jonjackson.xray.core.xray.CertInfo
import com.jonjackson.xray.core.xray.ComponentEntry
import com.jonjackson.xray.core.xray.ComponentType
import com.jonjackson.xray.core.xray.NativeLib
import com.jonjackson.xray.core.xray.PermEntry
import com.jonjackson.xray.core.xray.SecurityFlag
import com.jonjackson.xray.core.xray.SplitInfo
import com.jonjackson.xray.core.xray.XrayReport
import com.jonjackson.xray.core.perm.Risk
import com.jonjackson.xray.data.AppSettings
import com.jonjackson.xray.data.ThemeMode
import com.jonjackson.xray.ui.MainViewModel
import com.jonjackson.xray.ui.ScanProgress
import com.jonjackson.xray.ui.apps.AppsScreen
import com.jonjackson.xray.ui.components.HelpController
import com.jonjackson.xray.ui.components.LocalApp
import com.jonjackson.xray.ui.components.LocalHelp
import com.jonjackson.xray.ui.components.LocalSettings
import com.jonjackson.xray.ui.files.FilesScreen
import com.jonjackson.xray.ui.opening.OPENING_MS
import com.jonjackson.xray.ui.opening.OpeningScreen
import com.jonjackson.xray.ui.settings.SettingsScreen
import com.jonjackson.xray.ui.theme.XrayTheme
import com.jonjackson.xray.ui.watchlist.WatchlistScreen
import com.jonjackson.xray.ui.xray.XrayScreen
import com.jonjackson.xray.ui.xray.XrayTarget
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class UiShotsTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<XrayApp>()

    private fun host(theme: ThemeMode = ThemeMode.DARK, settings: AppSettings = AppSettings(theme = theme), content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent {
            XrayTheme(theme) {
                CompositionLocalProvider(LocalApp provides app, LocalSettings provides settings, LocalHelp provides HelpController()) {
                    androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
                        Box(Modifier.fillMaxSize()) { content() }
                    }
                }
            }
        }
    }

    private fun shot(name: String) = rule.onRoot().captureRoboImage("build/shots/$name.png")

    @Test fun opening() {
        rule.mainClock.autoAdvance = false
        host { OpeningScreen {} }
        val frames = listOf(100, 350, 600, 850, 1100, 1300, 1500, 1700, 1990)
        rule.mainClock.advanceTimeBy(100)
        frames.forEachIndexed { i, t ->
            shot("opening_%04d".format(t))
            if (i < frames.size - 1) rule.mainClock.advanceTimeBy((frames[i + 1] - t).toLong())
        }
    }

    private fun entry(label: String, pkg: String, risky: Int, split: Int = 0, target: Int = 35, system: Boolean = false, size: Long = 42_000_000) = AppEntry(
        pkg, label, "6.12.3", 61203, system, false, split, target, 26, size, 0, 1, false, true, 20, risky, true, listOf("/data/app/$pkg/base.apk"),
    )

    private fun scan(vararg ids: Pair<String, Int>) = SdkScan(ids.map { SdkHit(SdkSignatures.byId[it.first]!!, it.second) }, 12000, 3)

    private fun fakeApps(): Triple<List<AppEntry>, Map<String, SdkScan>, Map<String, Int>> {
        val apps = listOf(
            entry("Amazon Shopping", "com.amazon.mShop.android.shopping", 4, split = 3, size = 110_000_000),
            entry("Annke Vision", "com.anni.annkevision", 5, target = 29, size = 226_000_000),
            entry("BitTorrent Pro", "com.bittorrent.client.pro", 1),
            entry("Brave", "com.brave.browser", 3, split = 5, size = 259_000_000),
            entry("Proton Video Compressor", "com.arthur.hritik.proton.video.compressor", 1, size = 9_000_000),
            entry("Where's My Droid", "com.alienmanfc6.wheresmyandroid", 7, size = 16_500_000),
        )
        val scans = mapOf(
            apps[0].packageName to scan("amazon_ads" to 140, "firebase_analytics" to 40, "crashlytics" to 22),
            apps[1].packageName to scan("admob" to 300, "firebase_analytics" to 60, "gaid" to 4),
            apps[2].packageName to scan(),
            apps[3].packageName to scan("sentry" to 5),
            apps[5].packageName to scan("admob" to 220, "applovin" to 400, "fb_analytics" to 60, "appsflyer" to 30),
        )
        val scores = mapOf(apps[0].packageName to 41, apps[1].packageName to 23, apps[2].packageName to 88, apps[3].packageName to 79, apps[4].packageName to 94, apps[5].packageName to 12)
        return Triple(apps, scans, scores)
    }

    @Test fun appsDark() {
        val vm = MainViewModel(app); val (a, s, sc) = fakeApps(); vm.preview(a, s, sc, ScanProgress(5, 6))
        host { AppsScreen(vm, rememberLazyListState()) {} }
        rule.mainClock.advanceTimeBy(1500)
        shot("apps_dark")
    }

    @Test fun appsLight() {
        val vm = MainViewModel(app); val (a, s, sc) = fakeApps(); vm.preview(a, s, sc)
        host(ThemeMode.LIGHT) { AppsScreen(vm, rememberLazyListState()) {} }
        rule.mainClock.advanceTimeBy(1500)
        shot("apps_light")
    }

    private fun report(): XrayReport {
        val e = entry("Where's My Droid", "com.alienmanfc6.wheresmyandroid", 7, split = 2, size = 16_500_000)
        val perms = listOf("ACCESS_FINE_LOCATION", "ACCESS_BACKGROUND_LOCATION", "CAMERA", "RECORD_AUDIO", "READ_CONTACTS", "READ_SMS",
            "INTERNET", "POST_NOTIFICATIONS", "ACCESS_NETWORK_STATE", "RECEIVE_BOOT_COMPLETED", "WAKE_LOCK").mapIndexed { i, n ->
            PermEntry("android.permission.$n", PermissionCatalog.describe("android.permission.$n", null), i % 3 != 2)
        }.sortedByDescending { it.desc.risk.rank }
        val comps = listOf(
            ComponentEntry("${e.packageName}.MainActivity", ComponentType.ACTIVITY, true, null, true),
            ComponentEntry("${e.packageName}.SettingsActivity", ComponentType.ACTIVITY, false, null, true),
            ComponentEntry("${e.packageName}.TrackService", ComponentType.SERVICE, true, null, true),
            ComponentEntry("${e.packageName}.BootReceiver", ComponentType.RECEIVER, true, "android.permission.RECEIVE_BOOT_COMPLETED", true),
            ComponentEntry("androidx.core.content.FileProvider", ComponentType.PROVIDER, false, null, true),
        )
        val cert = CertInfo("CN=Alienman Tech,O=Alienman,C=US", "CN=Alienman Tech,O=Alienman,C=US", "4f2a91c3", 1262304000000, 4102444800000,
            "SHA256withRSA", "RSA", 2048, "32:A3:95:C2:E0:B1:2E:04:04:15:E1:A0:51:E1:F9:1B:76:63:C0:50:61:4B:28:C4:26:F8:8F:27:9D:35:A9:27",
            "39:AA:41:6E:EF:1F:93:53:A2:91:50:F4:FC:29:EB:C9:86:11:E7:AD", "CF:BE:D1:92:97:1E:55:DE:1F:73:AA:B0:E9:8F:D0:D4")
        return XrayReport(
            e, false, null, "Google Play Store", 10234, "/data/user/0/${e.packageName}", e.packageName,
            listOf(cert), false, perms, comps,
            listOf(NativeLib("arm64-v8a", "libsqlcipher.so", 3_200_000), NativeLib("armeabi-v7a", "libsqlcipher.so", 2_400_000)),
            listOf(SplitInfo("base", "/data/app/x/base.apk", 14_000_000), SplitInfo("config.arm64_v8a", "/data/app/x/split_config.arm64_v8a.apk", 2_000_000), SplitInfo("config.xxhdpi", "/data/app/x/split_config.xxhdpi.apk", 500_000)),
            listOf(
                SecurityFlag("Debug mode", "Debugging is switched off.", Risk.HIGH, true),
                SecurityFlag("Unencrypted traffic", "Allowed to send data without encryption (http://).", Risk.MEDIUM, false),
                SecurityFlag("Backup allowed", "The app's data can be copied off the phone with backup tools.", Risk.LOW, false),
                SecurityFlag("Modern Android target", "Built for Android 15 (API 35).", Risk.MEDIUM, true),
            ),
            2, 35,
        )
    }

    @Test fun xray() {
        val vm = MainViewModel(app)
        val r = report()
        host { XrayScreen(XrayTarget.Installed(r.entry), vm, {}, preview = r to scan("admob" to 220, "applovin" to 400, "fb_analytics" to 60, "appsflyer" to 30)) }
        rule.mainClock.advanceTimeBy(2500)
        shot("xray_top")
        rule.onRoot().performTouchInputSwipeUp()
        rule.mainClock.advanceTimeBy(1500)
        shot("xray_scrolled")
    }

    @Test fun watchlist() {
        TestPack.install(app.pack.dir); val vm = MainViewModel(app)
        host(settings = AppSettings(watch = setOf("com.whatsapp", "org.thoughtcrime.securesms", "com.miniclip.eightballpool"))) { WatchlistScreen(vm, {}, { _, _ -> }, {}) }
        rule.waitUntil(5000) { true }; Thread.sleep(600); rule.mainClock.advanceTimeBy(1200); shot("watchlist")
    }
    @Test fun watchlistEmpty() { val vm = MainViewModel(app); host { WatchlistScreen(vm, {}, { _, _ -> }, {}) }; rule.mainClock.advanceTimeBy(800); shot("watchlist_empty") }

    @Test fun searchResults() {
        TestPack.install(app.pack.dir)
        kotlinx.coroutines.runBlocking { app.pack.loadLocal() }
        val vm = MainViewModel(app); val (a, s, sc) = fakeApps(); vm.preview(a, s, sc)
        host { com.jonjackson.xray.ui.search.SearchScreen(vm, false, {}, {}, {}, {}, initialQuery = "") }
        Thread.sleep(800); rule.mainClock.advanceTimeBy(1500)
        shot("search_home")
    }

    @Test fun catalogueXray() {
        TestPack.install(app.pack.dir)
        val vm = MainViewModel(app)
        val e = kotlinx.coroutines.runBlocking { app.catalogue.entry("com.miniclip.eightballpool") }
        host { com.jonjackson.xray.ui.catalogue.CatalogueScreen("com.miniclip.eightballpool", vm, {}, {}, {}, {}, {}, preview = e) }
        Thread.sleep(600); rule.mainClock.advanceTimeBy(2500)
        shot("catalogue_top")
        rule.onRoot().performTouchInputSwipeUp(); rule.mainClock.advanceTimeBy(1500)
        shot("catalogue_scrolled")
    }

    @Test fun compare() {
        TestPack.install(app.pack.dir)
        val vm = MainViewModel(app); vm.preview(emptyList(), emptyMap(), emptyMap())
        host { com.jonjackson.xray.ui.compare.CompareScreen("com.whatsapp", "org.thoughtcrime.securesms", vm, {}) }
        Thread.sleep(800); rule.mainClock.advanceTimeBy(1500)
        shot("compare")
    }
    @Test fun settingsLight() { val vm = MainViewModel(app); host(ThemeMode.LIGHT) { SettingsScreen(vm) }; rule.mainClock.advanceTimeBy(800); shot("settings_light") }
    @Test fun xrayLight() {
        val vm = MainViewModel(app)
        val r = report()
        host(ThemeMode.LIGHT) { XrayScreen(XrayTarget.Installed(r.entry), vm, {}, preview = r to scan("admob" to 220, "applovin" to 400, "ironsource" to 300, "fb_analytics" to 60, "appsflyer" to 30, "tiktok_sdk" to 40)) }
        rule.mainClock.advanceTimeBy(2500)
        rule.onRoot().performTouchInputSwipeUp()
        rule.mainClock.advanceTimeBy(1500)
        shot("xray_light_kits")
    }
    @Test fun settings() { val vm = MainViewModel(app); host { SettingsScreen(vm) }; rule.mainClock.advanceTimeBy(800); shot("settings") }
    @Test fun files() { val vm = MainViewModel(app); host { FilesScreen(vm, false, {}, {}) }; rule.mainClock.advanceTimeBy(800); shot("files") }
}

private fun androidx.compose.ui.test.SemanticsNodeInteraction.performTouchInputSwipeUp() =
    performTouchInput { swipeUp(startY = bottom * 0.9f, endY = top + 10f, durationMillis = 400) }
