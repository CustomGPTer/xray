// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.catalogue

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jonjackson.xray.core.apps.AppEntry
import com.jonjackson.xray.core.files.ImportedApk
import com.jonjackson.xray.core.links.Links
import com.jonjackson.xray.core.links.ShareCard
import com.jonjackson.xray.core.pack.CatEntry
import com.jonjackson.xray.core.pack.NameRow
import com.jonjackson.xray.core.perm.PermissionCatalog
import com.jonjackson.xray.core.perm.Risk
import com.jonjackson.xray.core.scan.SdkHit
import com.jonjackson.xray.core.scan.SdkKind
import com.jonjackson.xray.core.scan.SdkSignatures
import com.jonjackson.xray.core.score.PrivacyScoring
import com.jonjackson.xray.core.xray.PermEntry
import com.jonjackson.xray.data.FetchMode
import com.jonjackson.xray.ui.MainViewModel
import com.jonjackson.xray.ui.components.ActionButton
import com.jonjackson.xray.ui.components.Hint
import com.jonjackson.xray.ui.components.LocalApp
import com.jonjackson.xray.ui.components.LocalSettings
import com.jonjackson.xray.ui.components.Pill
import com.jonjackson.xray.ui.components.SectionTitle
import com.jonjackson.xray.ui.components.Shimmer
import com.jonjackson.xray.ui.theme.LocalPalette
import com.jonjackson.xray.ui.xray.BigAction
import com.jonjackson.xray.ui.xray.Card
import com.jonjackson.xray.ui.xray.Enter
import com.jonjackson.xray.ui.xray.PermsCardView
import com.jonjackson.xray.ui.xray.ScoreCardView
import com.jonjackson.xray.ui.xray.SdkCardView
import kotlinx.coroutines.launch

/** X-ray of an app that isn't on the phone, from the signed daily pack. */
@Composable
fun CatalogueScreen(
    pkg: String, vm: MainViewModel, onBack: () -> Unit, onOpenCatalogue: (String) -> Unit,
    onOpenInstalled: (AppEntry) -> Unit, onOpenFetched: (ImportedApk) -> Unit, onCompare: (String) -> Unit,
    preview: CatEntry? = null,
) {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val pal = LocalPalette.current
    val settings = LocalSettings.current
    val scope = rememberCoroutineScope()
    val entry by produceState(preview, pkg) { if (preview == null) value = app.catalogue.entry(pkg) }
    val row by produceState<NameRow?>(null, pkg) { value = app.catalogue.row(pkg) }
    val loaded by produceState(preview != null, pkg) { if (preview == null) { app.catalogue.entry(pkg); value = true } }
    val apps by vm.apps.collectAsStateWithLifecycle()
    val installed = apps?.firstOrNull { it.packageName == pkg }
    val alts by produceState(emptyList<NameRow>(), entry) { entry?.let { e -> value = app.catalogue.alternatives(e.pkg, e.category, e.score) } }
    var fetching by remember { mutableStateOf(false) }
    val watched = pkg in settings.watch
    val e = entry
    val name = e?.name ?: row?.name ?: pkg

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val bgFade = MaterialTheme.colorScheme.background
        Canvas(Modifier.fillMaxWidth().height(360.dp)) {
            drawRect(Brush.radialGradient(listOf(pal.accent.copy(alpha = 0.16f), Color.Transparent), center = Offset(size.width * 0.2f, 0f), radius = size.width))
            drawRect(Brush.radialGradient(listOf(pal.accent2.copy(alpha = 0.12f), Color.Transparent), center = Offset(size.width * 0.95f, size.height * 0.3f), radius = size.width * 0.8f))
            val step = 28.dp.toPx(); var x = 0f
            while (x < size.width) { drawLine(pal.grid, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
            var y = 0f
            while (y < size.height) { drawLine(pal.grid, Offset(0f, y), Offset(size.width, y), 1f); y += step }
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, bgFade), startY = size.height * 0.45f))
        }
        LazyColumn(state = rememberLazyListState(), contentPadding = PaddingValues(bottom = 40.dp), modifier = Modifier.fillMaxSize()) {
            item(key = "hero") { Hero(pkg, name, e, row, installed != null, Modifier.statusBarsPadding().padding(top = 56.dp)) }
            if (!loaded) { item { Column(Modifier.padding(16.dp)) { repeat(3) { Shimmer(Modifier.fillMaxWidth().height(110.dp).padding(vertical = 6.dp).clip(RoundedCornerShape(22.dp))) } } }; return@LazyColumn }
            var i = 0
            item(key = "actions") {
                Enter(i++) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BigAction(if (watched) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, if (watched) "Watching" else "Watch", "alerts", Modifier.weight(1f)) {
                            scope.launch { app.settings.toggleWatch(pkg) }
                            Toast.makeText(ctx, if (watched) "Removed from your watchlist" else "Added to your watchlist", Toast.LENGTH_SHORT).show()
                        }
                        BigAction(Icons.AutoMirrored.Rounded.CompareArrows, "Compare", "side by side", Modifier.weight(1f)) { onCompare(pkg) }
                        BigAction(Icons.Rounded.CloudDownload, "Check", "on this phone", Modifier.weight(1f), enabled = !settings.offline && settings.fetchMode != FetchMode.NEVER) { fetching = true }
                        // A listing without a code check has no kit counts to share.
                        BigAction(Icons.Rounded.Share, "Share", "picture", Modifier.weight(1f), enabled = e?.score != null && e.source != "fdroid") {
                            scope.launch {
                                val icon = app.catalogue.icon(pkg)?.asAndroidBitmap()
                                e?.score?.let { s ->
                                    ShareCard.share(ctx, ShareCard.Data(name, pkg, icon, s, e.ads.size, e.trackers.size, PrivacyScoring.permCounts(e.perms).first, "Search for it in X-Ray: torusapps.com/xray"))
                                        ?.let { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show() }
                                }
                            }
                        }
                    }
                }
            }
            if (installed != null) item(key = "onphone") {
                Enter(i++) {
                    Banner(Icons.Rounded.PhoneAndroid, "This app is on your phone", "Open its full X-ray, checked on this phone.", pal.accent) { onOpenInstalled(installed) }
                }
            }
            if (e == null || e.score == null) {
                item(key = "notyet") {
                    Enter(i++) {
                        Card {
                            SectionTitle(if (e == null) "Not in today's list" else "Not checked yet", null, Icons.Rounded.Info)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                if (e == null) "X-Ray's daily list doesn't have this app yet. Check it on this phone instead: X-Ray fetches it, looks through its code, then deletes it."
                                else "The daily list knows this app but hasn't checked it yet. New apps are added every night. You can check it on this phone now.",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(12.dp))
                            if (!settings.offline && settings.fetchMode != FetchMode.NEVER) ActionButton("Check it on this phone", Icons.Rounded.CloudDownload) { fetching = true }
                            else Text(if (settings.offline) "Offline mode is on, so X-Ray can't fetch apps." else "Fetching apps is switched off in Settings.", style = MaterialTheme.typography.bodySmall, color = pal.medium)
                        }
                    }
                }
            }
            if (e != null && e.score != null) {
                val b = PrivacyScoring.Breakdown(e.score, e.lines)
                val all = (e.ads + e.trackers).mapNotNull { (id, n) -> SdkSignatures.byId[id]?.let { SdkHit(it, n) } }
                val ads = all.filter { it.sdk.kind == SdkKind.ADS }.sortedByDescending { it.classes }
                val trk = all.filter { it.sdk.kind != SdkKind.ADS }.sortedByDescending { it.classes }
                item(key = "score") { Enter(i++) { ScoreCardView(b) { SourceNote(e) } } }
                e.dataSafety?.let { ds -> item(key = "ds") { Enter(i++) { DataSafetyCard(ds, ads.size + trk.size, e.source != "fdroid") } } }
                // An F-Droid listing has no code check behind it, so it shows "not checked", never a green zero.
                val unknown = if (e.source == "fdroid") "Only the store listing has been read; the app's code hasn't been checked for kits yet." + (if (e.antiFeatures.any { it.contains("Track", true) }) " F-Droid's listing flags it for tracking." else "") else null
                item(key = "ads") { Enter(i++) { SdkCardView(ads, ads = true, editTip = false, unknown = unknown) } }
                item(key = "trk") { Enter(i++) { SdkCardView(trk, ads = false, editTip = false, unknown = unknown) } }
                if (e.antiFeatures.isNotEmpty()) item(key = "af") { Enter(i++) { AntiFeatures(e.antiFeatures) } }
                item(key = "perms") {
                    Enter(i++) {
                        val perms = remember(e) {
                            e.perms.map { PermEntry(it, PermissionCatalog.describe(it, ctx.packageManager), null) }
                                .sortedWith(compareByDescending<PermEntry> { it.desc.risk.rank }.thenBy { it.desc.title })
                        }
                        PermsCardView(perms)
                    }
                }
            }
            if (alts.isNotEmpty()) item(key = "alts") { Enter(i++) { AlternativesCard(alts, onOpenCatalogue) } }
            item(key = "stores") {
                Enter(i++) {
                    Card {
                        SectionTitle("Get it", null, Icons.AutoMirrored.Rounded.OpenInNew)
                        Spacer(Modifier.height(6.dp))
                        if (e?.onPlay != false) StoreRow("Google Play", "play.google.com") { Links.open(ctx, "https://play.google.com/store/apps/details?id=$pkg") }
                        if (e?.onFdroid == true || row?.fdroid == true) StoreRow("F-Droid", "f-droid.org") { Links.open(ctx, "https://f-droid.org/packages/$pkg/") }
                        Text("Opens in your browser. X-Ray doesn't install apps.", style = MaterialTheme.typography.labelSmall, color = pal.muted)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().statusBarsPadding().height(56.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f))) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
            }
            Spacer(Modifier.weight(1f))
            Pill("X-RAY", pal.accent, filled = false)
            Spacer(Modifier.width(8.dp))
        }
    }

    if (fetching) FetchSheet(pkg, name, e?.fdroidVersionCode, onDismiss = { fetching = false }, onDone = { fetching = false; onOpenFetched(it) })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Hero(pkg: String, name: String, e: CatEntry?, row: NameRow?, onPhone: Boolean, modifier: Modifier) {
    val pal = LocalPalette.current
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(112.dp).background(Brush.radialGradient(listOf(pal.accent.copy(alpha = 0.28f), Color.Transparent)), CircleShape))
            CatIcon(pkg, 88.dp)
        }
        Spacer(Modifier.height(14.dp))
        Text(name, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text(pkg, fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        (e?.dev ?: row?.dev)?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            e?.version?.takeIf { it.isNotBlank() && it != "VARY" }?.let { Pill("v${it.take(18)}", pal.muted) }
            installs(e?.installs ?: row?.installs ?: 0)?.let { Pill(it, pal.low) }
            (e?.category ?: row?.category)?.takeIf { it.isNotBlank() }?.let { Pill(it, pal.accent2) }
            if (e?.onPlay == true) Pill("Google Play", pal.muted)
            if (e?.onFdroid == true || row?.fdroid == true) Pill("F-Droid", pal.ok)
            if (onPhone) Pill("On this phone", pal.ok) else Pill("Not installed", pal.muted)
        }
        e?.summary?.let { Spacer(Modifier.height(10.dp)); Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
        Spacer(Modifier.height(16.dp))
    }
}

/** Says where the score came from, so it can be checked. */
@Composable
private fun SourceNote(e: CatEntry) {
    val ctx = LocalContext.current
    val pal = LocalPalette.current
    val v = e.checkedVersion?.let { " $it" } ?: ""
    val on = e.checkedOn?.let { d -> runCatching { java.time.LocalDate.parse(d).format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.UK)) }.getOrDefault(d) } ?: ""
    val (text, link) = when (e.source) {
        "own" -> "X-Ray downloaded version$v and checked its code on $on." to null
        "exodus" -> "From Exodus Privacy's report on version$v ($on). Exodus lists kits it found but not how much of each, so bars aren't shown." to "https://reports.exodus-privacy.eu.org/en/reports/${e.pkg}/latest/"
        "fdroid" -> "From F-Droid's listing of version$v. Its code hasn't been checked, so the score covers permissions only and kits aren't known yet. F-Droid only carries open-source apps and flags ones that track you." to null
        else -> "" to null
    }
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(12.dp)) {
        Icon(Icons.Rounded.Info, null, tint = pal.accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            link?.let { Text("See Exodus Privacy's report", style = MaterialTheme.typography.labelMedium, color = pal.accent, modifier = Modifier.padding(top = 4.dp).clickable { Links.open(ctx, it) }) }
            Text("Tap Check to look through the app's own code on this phone.", style = MaterialTheme.typography.labelSmall, color = pal.muted, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

private val antiFeatureText = mapOf(
    "Ads" to "Shows adverts.", "Tracking" to "Tracks or reports what you do.", "NonFreeNet" to "Relies on a service that isn't open source.",
    "NonFreeAdd" to "Promotes apps or add-ons that aren't open source.", "NonFreeDep" to "Needs another app that isn't open source.",
    "NonFreeAssets" to "Contains artwork or media that isn't free to reuse.", "TetheredNet" to "Only works with the developer's own server.",
    "KnownVuln" to "Has a known security problem.", "NoSourceSince" to "Its newer source code isn't public.", "UpstreamNonFree" to "The original version isn't open source.",
    "DisabledAlgorithm" to "Signed with a weak, outdated method.", "NSFW" to "Contains adult content.",
)

@Composable
private fun AntiFeatures(list: List<String>) {
    val pal = LocalPalette.current
    Card {
        SectionTitle("F-Droid warnings", Hint("help_af", "F-Droid warnings", "F-Droid marks open-source apps that do things you might not want, which it calls anti-features."), Icons.Rounded.Warning)
        Spacer(Modifier.height(8.dp))
        list.forEach { a ->
            Row(Modifier.padding(vertical = 5.dp)) {
                Box(Modifier.padding(top = 6.dp).size(8.dp).background(if (a == "Tracking" || a == "Ads" || a == "KnownVuln") pal.high else pal.medium, CircleShape))
                Spacer(Modifier.width(12.dp))
                Column { Text(a, style = MaterialTheme.typography.titleSmall); Text(antiFeatureText[a] ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
fun Banner(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, text: String, c: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(20.dp))
            .background(Brush.horizontalGradient(listOf(c.copy(alpha = 0.16f), c.copy(alpha = 0.05f)))).border(1.dp, c.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StoreRow(name: String, host: String, onClick: () -> Unit) {
    val pal = LocalPalette.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, color = pal.accent)
            Text(host, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = pal.muted, modifier = Modifier.size(18.dp))
    }
}

/** Asks first (unless the user chose "automatically"), then fetches, checks, and opens the full X-ray. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FetchSheet(pkg: String, name: String, fdroidVc: Long?, onDismiss: () -> Unit, onDone: (ImportedApk) -> Unit) {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val pal = LocalPalette.current
    val settings = LocalSettings.current
    val scope = rememberCoroutineScope()
    val (store, _) = remember { app.fetcher.sourceFor(pkg, fdroidVc) }
    var running by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var mb by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    // Unticked until the user chooses it, and only saved once a download has actually worked.
    var dontAsk by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun go() {
        running = true; error = null
        job = scope.launch {
            runCatching {
                app.fetcher.fetch(pkg, fdroidVc) { done, total ->
                    progress = if (total > 0) done / total.toFloat() else 0f
                    mb = "%.1f MB".format(done / 1048576.0) + if (total > 0) " of %.1f MB".format(total / 1048576.0) else ""
                }
            }.onSuccess {
                if (dontAsk && settings.fetchMode == FetchMode.ASK) app.settings.update { s -> s.copy(fetchMode = FetchMode.AUTO) }
                onDone(it)
            }.onFailure { if (it !is kotlinx.coroutines.CancellationException) error = it.message ?: "Couldn't fetch this app."; running = false }
        }
    }
    fun cancel() { job?.cancel(); job = null; running = false; progress = 0f; mb = "" }
    LaunchedEffect(Unit) { if (settings.fetchMode == FetchMode.AUTO) go() }
    // Dismissing while it runs cancels the download.
    ModalBottomSheet(onDismissRequest = { if (running) cancel(); onDismiss() }, sheetState = rememberModalBottomSheetState(true), containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 26.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CatIcon(pkg, 46.dp)
                Spacer(Modifier.width(12.dp))
                Column { Text("Check $name", style = MaterialTheme.typography.titleLarge); Text("From $store", style = MaterialTheme.typography.bodySmall, color = pal.muted) }
            }
            Spacer(Modifier.height(14.dp))
            if (!running && error == null) {
                Text("X-Ray downloads the app from $store, looks through its code on this phone, then deletes it. It isn't installed.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Text("$store sees this phone download the app, the same as visiting it in a browser. Nothing else is sent. Large apps use a lot of data, so Wi-Fi is best.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (settings.fetchMode == FetchMode.ASK) Row(Modifier.padding(top = 8.dp).clickable { dontAsk = !dontAsk }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(dontAsk, { dontAsk = it }, colors = CheckboxDefaults.colors(checkedColor = pal.accent))
                    Text("Don't ask again (change this in Settings)", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(12.dp))
                ActionButton("Fetch and check", Icons.Rounded.CloudDownload) { go() }
            }
            if (running) {
                Text("Fetching… $mb", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                if (progress > 0f) LinearProgressIndicator({ progress }, Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)), color = pal.accent, trackColor = pal.accent.copy(alpha = 0.15f))
                else LinearProgressIndicator(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)), color = pal.accent, trackColor = pal.accent.copy(alpha = 0.15f))
                Spacer(Modifier.height(12.dp))
                Text("Cancel", color = pal.accent, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(pal.accent.copy(alpha = 0.12f)).clickable { cancel() }.padding(horizontal = 16.dp, vertical = 9.dp))
            }
            error?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = pal.medium)
                Spacer(Modifier.height(6.dp))
                Text("You can download the app yourself and open the file in X-Ray's Search tab to check it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                ActionButton("Try again", Icons.Rounded.CloudDownload) { go() }
            }
        }
    }
    @Suppress("unused") val k = FontWeight.Bold to Risk.HIGH
}
