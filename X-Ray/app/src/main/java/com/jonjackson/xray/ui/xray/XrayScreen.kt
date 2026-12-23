// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.xray

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jonjackson.xray.core.apps.AppEntry
import com.jonjackson.xray.core.files.ApkFiles
import com.jonjackson.xray.core.files.ImportedApk
import com.jonjackson.xray.core.perm.Risk
import com.jonjackson.xray.core.scan.SdkHit
import com.jonjackson.xray.core.scan.SdkScan
import com.jonjackson.xray.core.scan.SdkScanEngine
import com.jonjackson.xray.core.xray.CertInfo
import com.jonjackson.xray.core.xray.ComponentType
import com.jonjackson.xray.core.xray.PrivacyScore
import com.jonjackson.xray.core.xray.SchemeInfo
import com.jonjackson.xray.core.xray.XrayAnalyzer
import com.jonjackson.xray.core.xray.XrayReport
import com.jonjackson.xray.ui.MainViewModel
import com.jonjackson.xray.ui.components.AppIcon
import com.jonjackson.xray.ui.components.GlassCard
import com.jonjackson.xray.ui.components.Hints
import com.jonjackson.xray.ui.components.KeyValue
import com.jonjackson.xray.ui.components.LocalApp
import com.jonjackson.xray.ui.components.LocalHelp
import com.jonjackson.xray.ui.components.Pill
import com.jonjackson.xray.ui.components.SectionTitle
import com.jonjackson.xray.ui.components.Shimmer
import com.jonjackson.xray.ui.components.TipCard
import com.jonjackson.xray.ui.components.forRisk
import com.jonjackson.xray.ui.components.forScore
import com.jonjackson.xray.ui.components.formatDate
import com.jonjackson.xray.ui.components.formatDateTime
import com.jonjackson.xray.ui.components.formatSize
import com.jonjackson.xray.ui.components.shared
import com.jonjackson.xray.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface XrayTarget {
    val key: String
    val iconKey: String
    data class Installed(val entry: AppEntry) : XrayTarget { override val key = entry.packageName; override val iconKey = entry.packageName }
    data class Archive(val file: ImportedApk) : XrayTarget { override val key = "file:" + file.id; override val iconKey = file.basePath }
}

@Composable
fun XrayScreen(
    target: XrayTarget, vm: MainViewModel, onBack: () -> Unit, onRemoved: () -> Unit = {},
    preview: Pair<XrayReport, SdkScan?>? = null, onEdit: (XrayTarget) -> Unit = {},
    onOpenCatalogue: (String) -> Unit = {}, onCompare: (String) -> Unit = {},
) {
    val app = LocalApp.current
    var report by remember { mutableStateOf(preview?.first) }
    var error by remember { mutableStateOf<String?>(null) }
    var scan by remember { mutableStateOf(preview?.second) }

    LaunchedEffect(target.key) {
        if (preview != null) return@LaunchedEffect
        runCatching {
            when (target) {
                is XrayTarget.Installed -> app.xray.analyseInstalled(target.entry.packageName)
                is XrayTarget.Archive -> app.xray.analyseArchive(target.file.basePath, target.file.splitPaths)
            }
        }.onSuccess { report = it }.onFailure { error = it.message ?: "Couldn't read this app." }
    }
    LaunchedEffect(target.key, report) {
        if (preview != null) return@LaunchedEffect
        val r = report ?: return@LaunchedEffect
        scan = when (target) {
            is XrayTarget.Installed -> runCatching { vm.scanNow(target.entry) }.getOrNull()
            is XrayTarget.Archive -> withContext(Dispatchers.IO) { SdkScanEngine.scan(r.entry.apkPaths.map(::File)) }
        }
        if (target is XrayTarget.Archive) {
            val f = target.file.copy(label = r.entry.label, packageName = r.entry.packageName)
            app.files.remember(f); vm.refreshRecent()
        }
    }

    LaunchedEffect(report, scan) {
        val r = report; val sc = scan
        if (preview == null && r != null && sc != null && sc.complete && target is XrayTarget.Installed) vm.reportScore(target.entry.packageName, PrivacyScore.compute(r, sc).score)
    }
    var retry by remember { mutableStateOf(0) }
    LaunchedEffect(retry) {
        if (retry == 0) return@LaunchedEffect
        val r = report ?: return@LaunchedEffect
        scan = null
        scan = when (target) {
            is XrayTarget.Installed -> runCatching { vm.scanNow(target.entry, force = true) }.getOrNull()
            is XrayTarget.Archive -> withContext(Dispatchers.IO) { SdkScanEngine.scan(r.entry.apkPaths.map(::File)) }
        }
    }

    // What the daily pack knows about this app: the developer's Data safety answers and safer alternatives.
    val pkgName = report?.entry?.packageName
    val cat by androidx.compose.runtime.produceState<com.jonjackson.xray.core.pack.CatEntry?>(null, pkgName) { pkgName?.let { value = app.catalogue.entry(it) } }
    val alts by androidx.compose.runtime.produceState(emptyList<com.jonjackson.xray.core.pack.NameRow>(), cat, scan, report) {
        val c = cat; val r = report; val sc = scan
        if (c != null && r != null && sc != null && sc.complete) value = app.catalogue.alternatives(c.pkg, c.category, PrivacyScore.compute(r, sc).score)
    }
    val ctxShare = LocalContext.current
    val shareScope = rememberCoroutineScope()

    val listState = rememberLazyListState()
    val scrolled by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 180 } }
    val pal = LocalPalette.current
    val entry = report?.entry ?: (target as? XrayTarget.Installed)?.entry
    val archivePath = (target as? XrayTarget.Archive)?.file?.basePath

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // ambient glow behind the hero
        val bgFade = MaterialTheme.colorScheme.background
        Canvas(Modifier.fillMaxWidth().height(360.dp)) {
            drawRect(Brush.radialGradient(listOf(pal.accent.copy(alpha = 0.16f), Color.Transparent), center = Offset(size.width * 0.2f, 0f), radius = size.width))
            drawRect(Brush.radialGradient(listOf(pal.accent2.copy(alpha = 0.12f), Color.Transparent), center = Offset(size.width * 0.95f, size.height * 0.3f), radius = size.width * 0.8f))
            val step = 28.dp.toPx()
            var x = 0f
            while (x < size.width) { drawLine(pal.grid, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
            var y = 0f
            while (y < size.height) { drawLine(pal.grid, Offset(0f, y), Offset(size.width, y), 1f); y += step }
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, bgFade), startY = size.height * 0.45f))
        }

        LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 40.dp), modifier = Modifier.fillMaxSize()) {
            item(key = "hero") {
                Hero(target, entry, report, archivePath, Modifier.statusBarsPadding().padding(top = 56.dp))
            }
            if (error != null) {
                item(key = "err") { ErrorCard(error!!) }
            } else if (report == null) {
                item(key = "loading") { LoadingCards() }
            } else {
                val r = report!!
                var i = 0
                item(key = "actions") { Enter(i++) { ActionRow(target, r, scan, onRemoved, onEdit) } }
                if (r.entry.isSystem) item(key = "sys") { Enter(i++) { TipCard(Hints.systemApp, Modifier.padding(horizontal = 16.dp, vertical = 6.dp), warning = true) } }
                item(key = "score") { Enter(i++) { ScoreCard(r, scan) { retry++ } } }
                cat?.dataSafety?.let { ds -> item(key = "ds") { Enter(i++) { com.jonjackson.xray.ui.catalogue.DataSafetyCard(ds, (scan?.hits?.size ?: 0), scan != null) } } }
                item(key = "ads") { Enter(i++) { SdkCard(scan, ads = true) } }
                item(key = "trk") { Enter(i++) { SdkCard(scan, ads = false) } }
                item(key = "perms") { Enter(i++) { PermsCard(r) } }
                item(key = "sec") { Enter(i++) { SecurityCard(r) } }
                item(key = "sig") { Enter(i++) { SignatureCard(r) } }
                item(key = "comp") { Enter(i++) { ComponentsCard(r) } }
                item(key = "native") { Enter(i++) { NativeCard(r) } }
                item(key = "files") { Enter(i++) { FilesCard(r) } }
                item(key = "details") { Enter(i++) { DetailsCard(r, scan) } }
                if (alts.isNotEmpty()) item(key = "alts") { Enter(i++) { com.jonjackson.xray.ui.catalogue.AlternativesCard(alts, onOpenCatalogue) } }
            }
        }

        // top bar
        val barA by animateFloatState(if (scrolled) 1f else 0f)
        Row(
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.background.copy(alpha = barA))
                .statusBarsPadding().height(56.dp).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f))) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
            }
            Spacer(Modifier.width(12.dp))
            Text(entry?.label ?: "X-ray", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).graphicsLayer { alpha = barA; translationY = (1 - barA) * 12f })
            // Comparing and sharing need a finished check: a partial one has no final score.
            if (report != null && scan?.complete == true) {
                IconButton(onClick = { onCompare(target.key) }) { Icon(Icons.AutoMirrored.Rounded.CompareArrows, "Compare with another app") }
                IconButton(onClick = {
                    val r = report!!; val sc = scan!!
                    shareScope.launch {
                        val icon = app.apps.icon(r.entry.packageName, r.archivePath, 256)?.asAndroidBitmap()
                        com.jonjackson.xray.core.links.ShareCard.share(ctxShare, com.jonjackson.xray.core.links.ShareCard.Data(
                            r.entry.label, r.entry.packageName, icon, PrivacyScore.compute(r, sc).score, sc.ads.size, sc.trackers.size,
                            r.perms.count { it.desc.risk == Risk.HIGH }, "Check your own apps with X-Ray: torusapps.com/xray"))
                            ?.let { Toast.makeText(ctxShare, it, Toast.LENGTH_LONG).show() }
                    }
                }) { Icon(Icons.Rounded.Share, "Share a picture of this X-ray") }
            }
            Pill("X-RAY", pal.accent, filled = false)
            Spacer(Modifier.width(8.dp))
        }
    }
}

@Composable
private fun animateFloatState(target: Float): androidx.compose.runtime.State<Float> =
    androidx.compose.animation.core.animateFloatAsState(target, tween(220), label = "a")

/** Staggered rise-and-fade for each card. */
@Composable
internal fun Enter(index: Int, content: @Composable () -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(40L * index.coerceAtMost(8)); a.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
    Box(Modifier.graphicsLayer { alpha = a.value; translationY = (1 - a.value) * 60f }) { content() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Hero(target: XrayTarget, entry: AppEntry?, r: XrayReport?, archivePath: String?, modifier: Modifier) {
    val pal = LocalPalette.current
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(112.dp).background(Brush.radialGradient(listOf(pal.accent.copy(alpha = 0.28f), Color.Transparent)), CircleShape))
            AppIcon(entry?.packageName ?: target.key, archivePath, size = 88.dp, modifier = Modifier.shared("icon-${target.iconKey}"))
        }
        Spacer(Modifier.height(14.dp))
        Text(entry?.label ?: (target as? XrayTarget.Archive)?.file?.displayName ?: "", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text(entry?.packageName ?: "", fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        if (entry != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("v${entry.versionName.take(18)}", pal.muted)
            Pill("Targets Android ${XrayAnalyzer.sdkShort(entry.targetSdk)}", if (entry.targetSdk < 30) pal.medium else pal.low)
            Pill(formatSize(entry.sizeBytes), pal.muted)
            if (entry.isSplit) Pill("${entry.splitCount + 1} APKs", pal.accent2)
            if (target is XrayTarget.Archive) Pill(target.file.format + " file", pal.accent, icon = Icons.Rounded.FolderZip)
            else if (entry.isSystem) Pill("System", pal.medium, icon = Icons.Rounded.Lock)
            if (r?.installer != null) Pill("From ${r.installer}", pal.muted)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ActionRow(target: XrayTarget, r: XrayReport, scan: com.jonjackson.xray.core.scan.SdkScan?, onRemoved: () -> Unit, onEdit: (XrayTarget) -> Unit) {
    val ctx = LocalContext.current
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val e = r.entry
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(if (e.isSplit) "application/octet-stream" else "application/vnd.android.package-archive")) { uri ->
        if (uri != null) scope.launch {
            runCatching { app.files.export(e, uri) }
                .onSuccess { Toast.makeText(ctx, "Saved", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(ctx, "Couldn't save: ${it.message}", Toast.LENGTH_LONG).show() }
        }
    }
    var making by remember { mutableStateOf(false) }
    val report = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch {
            making = true
            runCatching {
                val icon = app.apps.icon(e.packageName, r.archivePath, 192)?.asAndroidBitmap()
                withContext(Dispatchers.IO) {
                    val doc = com.jonjackson.xray.core.report.SecurityReport.build(r, scan)
                    ctx.contentResolver.openOutputStream(uri, "w")!!.use { com.jonjackson.xray.core.report.SecurityReport.writePdf(doc, icon, it) }
                }
            }.onSuccess { Toast.makeText(ctx, "Security report saved", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(ctx, "Couldn't make the report: ${it.message}", Toast.LENGTH_LONG).show() }
            making = false
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BigAction(Icons.Rounded.Edit, "Edit", "in APK Editor", modifier = Modifier.weight(1f)) { onEdit(target) }
        // The PDF waits for the code check, so its score always matches the finished on-screen review.
        BigAction(Icons.Rounded.Description, "Report", if (making) "making…" else if (scan == null) "after check" else "PDF", modifier = Modifier.weight(1f), enabled = !making && scan != null) {
            report.launch("${e.label.replace(Regex("[^A-Za-z0-9 ._-]"), "")} security report.pdf")
        }
        if (target is XrayTarget.Installed) {
            BigAction(Icons.Rounded.Download, "Save", if (e.isSplit) ".apks" else ".apk", modifier = Modifier.weight(1f)) { saver.launch(ApkFiles.exportName(e)) }
            BigAction(Icons.Rounded.Tune, "App info", "Android", modifier = Modifier.weight(1f)) {
                ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${e.packageName}")))
            }
        } else if (target is XrayTarget.Archive) {
            BigAction(Icons.Rounded.Delete, "Remove", "from workspace", modifier = Modifier.weight(1f)) {
                scope.launch { app.files.forget(target.file.id); onRemoved() }
            }
        }
        if (target !is XrayTarget.Installed) BigAction(Icons.Rounded.ContentCopy, "Copy", "package", modifier = Modifier.weight(1f)) {
            scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("package", e.packageName))) }
            Toast.makeText(ctx, "Package name copied", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
internal fun BigAction(icon: ImageVector, title: String, sub: String, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val pal = LocalPalette.current
    val a = if (enabled) 1f else 0.42f
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, pal.cardBorder, RoundedCornerShape(18.dp))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = pal.accent.copy(alpha = a), modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface.copy(alpha = a))
        Text(sub, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = a), maxLines = 1)
    }
}

@Composable
internal fun Card(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).animateContentSize(), content = content)
}

@Composable
private fun ScoreCard(r: XrayReport, scan: SdkScan?, onRetry: () -> Unit) {
    val b = remember(r, scan) { PrivacyScore.compute(r, scan) }
    val pal = LocalPalette.current
    when {
        scan == null -> ScoreCardView(null)
        !scan.complete -> ScoreCardView(null, waitingTitle = "Check not finished", waitingText = "${scan.problem ?: "Some code couldn't be read"}, so there's no score yet. Kits in the unread code wouldn't be found.", spinning = false) {
            Text("Try again", color = pal.accent, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 10.dp).clip(RoundedCornerShape(50)).background(pal.accent.copy(alpha = 0.12f)).clickable { onRetry() }.padding(horizontal = 16.dp, vertical = 9.dp))
        }
        else -> ScoreCardView(b)
    }
}

/** The privacy score card. [b] null means the code is still being checked. */
@Composable
internal fun ScoreCardView(b: PrivacyScore.Breakdown?, waitingTitle: String = "Scanning code…", waitingText: String = "Looking for ad and tracking kits.", spinning: Boolean = true, below: (@Composable () -> Unit)? = null) {
    val pal = LocalPalette.current
    Card {
        SectionTitle("Privacy score", Hints.privacyScore, Icons.Rounded.Shield)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Gauge(b?.score, spinning)
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                if (b == null) {
                    Text(waitingTitle, style = MaterialTheme.typography.titleMedium)
                    Text(waitingText, style = MaterialTheme.typography.bodySmall, color = pal.muted)
                } else {
                    Text(b.grade, style = MaterialTheme.typography.headlineSmall, color = pal.forScore(b.score))
                    Spacer(Modifier.height(4.dp))
                    if (b.lines.isEmpty()) Text("Nothing worrying found.", style = MaterialTheme.typography.bodySmall, color = pal.muted)
                    // Every deduction is listed, so the lines always add up to the score.
                    b.lines.forEach { (t, v) ->
                        Row(Modifier.padding(vertical = 1.dp)) {
                            Text(t, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Text("$v", style = MaterialTheme.typography.bodySmall, color = pal.high, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        below?.invoke()
    }
}

@Composable
internal fun Gauge(score: Int?, spinning: Boolean = true) {
    val pal = LocalPalette.current
    val anim = remember { Animatable(0f) }
    LaunchedEffect(score) { if (score != null) anim.animateTo(score / 100f, tween(1200, easing = FastOutSlowInEasing)) }
    val track = MaterialTheme.colorScheme.outlineVariant
    val col = if (score == null) pal.muted else pal.forScore(score)
    Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(112.dp)) {
            val sw = 10.dp.toPx()
            val d = size.minDimension - sw
            drawArc(track, 135f, 270f, false, Offset(sw / 2, sw / 2), Size(d, d), style = Stroke(sw, cap = StrokeCap.Round))
            drawArc(Brush.sweepGradient(listOf(col.copy(alpha = 0.55f), col, col.copy(alpha = 0.55f))), 135f, 270f * anim.value, false, Offset(sw / 2, sw / 2), Size(d, d), style = Stroke(sw, cap = StrokeCap.Round))
        }
        if (score == null) { if (spinning) CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.5.dp, color = pal.accent) else Text("–", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = col) }
        else Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Rounded while moving, and the exact score once it settles.
            Text("${if (anim.isRunning) kotlin.math.round(anim.value * 100).toInt() else score}", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = col)
            Text("/ 100", fontSize = 11.sp, color = pal.muted)
        }
    }
}

@Composable
private fun SdkCard(scan: SdkScan?, ads: Boolean) = SdkCardView(scan?.let { if (ads) it.ads else it.trackers }, ads, editTip = true,
    unknown = if (scan != null && !scan.complete) "The code check didn't finish, so kits in the unread code wouldn't be listed here." else null)

/** Advertising kits or trackers. A hit with 0 classes came from an Exodus Privacy report rather than our own scan. */
@Composable
internal fun SdkCardView(hits: List<SdkHit>?, ads: Boolean, editTip: Boolean, unknown: String? = null) {
    val pal = LocalPalette.current
    val colour = if (ads) pal.high else pal.medium
    Card {
        SectionTitle(if (ads) "Advertising kits" else "Trackers", if (ads) Hints.ads else Hints.trackers, if (ads) Icons.Rounded.Campaign else Icons.Rounded.Radar,
            trailing = { if (hits != null && (unknown == null || hits.isNotEmpty())) Pill(hits.size.toString(), if (hits.isEmpty()) pal.ok else colour) })
        Spacer(Modifier.height(8.dp))
        // No green "none found" unless the code was actually checked.
        if (unknown != null) Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Info, null, tint = pal.muted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(unknown, style = MaterialTheme.typography.bodyMedium, color = pal.muted)
        }
        when {
            hits == null -> repeat(2) { Shimmer(Modifier.fillMaxWidth().height(44.dp).padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp))) }
            hits.isEmpty() && unknown != null -> Unit
            hits.isEmpty() -> Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, tint = pal.ok, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (ads) "No known advertising kits found." else "No known trackers found.", style = MaterialTheme.typography.bodyMedium, color = pal.muted)
            }
            else -> {
                val max = hits.maxOf { it.classes }.coerceAtLeast(1)
                hits.forEach { h ->
                    Column(Modifier.padding(vertical = 7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            com.jonjackson.xray.ui.components.SdkLogo(h.sdk, 34.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(h.sdk.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(6.dp).background(colour, CircleShape))
                                    Spacer(Modifier.width(6.dp))
                                    Text(h.sdk.category.label + "  ·  " + com.jonjackson.xray.core.scan.SdkBrands.of(h.sdk).company, fontSize = 11.sp, color = pal.muted, maxLines = 1)
                                }
                            }
                        }
                        Text(h.sdk.about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 46.dp, top = 4.dp))
                        if (h.classes > 0) Row(Modifier.padding(start = 46.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Bar(h.classes / max.toFloat(), colour, Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Text("${h.classes} classes", fontSize = 11.sp, color = pal.muted)
                        }
                    }
                }
                if (editTip) {
                    Spacer(Modifier.height(4.dp))
                    Text(if (ads) "Tap Edit to switch these off in a copy, using APK Editor's Ad remover." else "Tap Edit to switch these off in a copy, using APK Editor's Tracker remover.", style = MaterialTheme.typography.labelSmall, color = pal.muted)
                }
            }
        }
    }
}

@Composable
internal fun Bar(f: Float, c: Color, modifier: Modifier) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(f) { a.animateTo(f, tween(700, easing = FastOutSlowInEasing)) }
    Box(modifier.height(5.dp).clip(RoundedCornerShape(50)).background(c.copy(alpha = 0.12f))) {
        Box(Modifier.fillMaxWidth(a.value.coerceIn(0.02f, 1f)).height(5.dp).clip(RoundedCornerShape(50)).background(c))
    }
}

@Composable
private fun PermsCard(r: XrayReport) = PermsCardView(r.perms)

@Composable
internal fun PermsCardView(perms: List<com.jonjackson.xray.core.xray.PermEntry>) {
    val r = object { val perms = perms }
    val pal = LocalPalette.current
    var showAll by remember { mutableStateOf(false) }
    val counts = Risk.entries.associateWith { k -> r.perms.count { it.desc.risk == k } }
    Card {
        SectionTitle("Permissions", Hints.permissions, Icons.Rounded.Key, trailing = { Pill("${r.perms.size}", pal.muted) })
        if (r.perms.isEmpty()) {
            Text("This app asks for no permissions at all.", style = MaterialTheme.typography.bodyMedium, color = pal.muted, modifier = Modifier.padding(top = 8.dp))
            return@Card
        }
        Spacer(Modifier.height(10.dp))
        // stacked risk bar
        Row(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))) {
            Risk.entries.forEach { k -> val n = counts[k] ?: 0; if (n > 0) Box(Modifier.weight(n.toFloat()).height(8.dp).background(pal.forRisk(k))) }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Risk.entries.forEach { k -> val n = counts[k] ?: 0; if (n > 0) Legend(pal.forRisk(k), "$n ${k.label.lowercase()}") }
        }
        Spacer(Modifier.height(8.dp))
        val shown = if (showAll) r.perms else r.perms.take(8)
        shown.forEach { p ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Box(Modifier.padding(top = 6.dp).size(8.dp).background(pal.forRisk(p.desc.risk), CircleShape))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.desc.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f, false))
                        if (p.granted != null) { Spacer(Modifier.width(8.dp)); Pill(if (p.granted) "Allowed" else "Not allowed", if (p.granted) pal.accent else pal.muted) }
                    }
                    Text(p.desc.plain, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(p.name, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, color = pal.muted.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (r.perms.size > 8) ExpandToggle(showAll, r.perms.size) { showAll = !showAll }
    }
}

@Composable
internal fun Legend(c: Color, t: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(c, CircleShape)); Spacer(Modifier.width(5.dp))
        Text(t, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun ExpandToggle(expanded: Boolean, total: Int, onClick: () -> Unit) {
    val pal = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (expanded) "Show less" else "Show all $total", color = pal.accent, style = MaterialTheme.typography.labelLarge)
        Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = pal.accent)
    }
}

@Composable
private fun SecurityCard(r: XrayReport) {
    val pal = LocalPalette.current
    val passed = r.flags.count { it.passed }
    Card {
        SectionTitle("Security checks", Hints.security, Icons.Rounded.GppMaybe, trailing = { Pill("$passed/${r.flags.size} passed", if (passed == r.flags.size) pal.ok else pal.medium) })
        Spacer(Modifier.height(6.dp))
        r.flags.forEach { f ->
            Row(Modifier.padding(vertical = 7.dp)) {
                Icon(if (f.passed) Icons.Rounded.CheckCircle else Icons.Rounded.Warning, null,
                    tint = if (f.passed) pal.ok else pal.forRisk(f.severity), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(f.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(f.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SignatureCard(r: XrayReport) {
    val pal = LocalPalette.current
    val app = LocalApp.current
    val help = LocalHelp.current
    var schemes by remember { mutableStateOf<SchemeInfo?>(null) }
    var checking by remember { mutableStateOf(false) }
    var schemeError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Card {
        SectionTitle("Signature", Hints.signing, Icons.Rounded.Fingerprint)
        if (r.certs.isEmpty()) Text("No signing certificate found.", color = pal.high, style = MaterialTheme.typography.bodyMedium)
        r.certs.forEachIndexed { i, c ->
            if (i > 0) Spacer(Modifier.height(12.dp))
            CertBlock(c, if (r.certRotated) (if (i == r.certs.lastIndex) "Current key" else "Older key ${i + 1}") else null)
        }
        if (r.certRotated) Text("This developer has rotated their signing key.", style = MaterialTheme.typography.bodySmall, color = pal.muted)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Signature schemes", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            IconButton(onClick = { help.current = Hints.schemes }, modifier = Modifier.size(32.dp)) { Icon(Icons.Rounded.Info, "What are schemes?", tint = pal.muted, modifier = Modifier.size(18.dp)) }
        }
        when {
            schemes != null -> {
                val s = schemes!!
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                    listOf("v1" to s.v1, "v2" to s.v2, "v3" to s.v3, "v3.1" to s.v31, "v4" to s.v4).forEach { (n, ok) ->
                        Pill(n, if (ok) pal.ok else pal.muted, icon = if (ok) Icons.Rounded.CheckCircle else null)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (s.verified) Icons.Rounded.Verified else Icons.Rounded.Warning, null, tint = if (s.verified) pal.ok else pal.high, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (s.verified) (if (s.parts.size > 1) "Every part is intact and signed by the same key." else "Signature is intact — the file hasn't been changed since it was signed.")
                        else if (s.parts.size > 1) "Signature check failed for part of this app — see below." else "Signature check failed — this file may have been modified.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (s.parts.size > 1) Text("Checked all ${s.parts.size} files: " + s.parts.joinToString { (if (it.ok) "✓ " else "✗ ") + it.name }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                s.problems.forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = pal.high) }
            }
            checking -> Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = pal.accent)
                Spacer(Modifier.width(10.dp))
                Text("Checking the whole file — large apps take a few seconds…", style = MaterialTheme.typography.bodySmall, color = pal.muted)
            }
            else -> Column {
                Text(if (r.entry.apkPaths.size > 1) "Reads all ${r.entry.apkPaths.size} files of this app to confirm they're intact and signed by the same key." else "Reads the whole file to confirm which signing methods were used.", style = MaterialTheme.typography.bodySmall, color = pal.muted)
                Text(
                    "Check now", color = pal.accent, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(50)).background(pal.accent.copy(alpha = 0.12f))
                        .clickable {
                            checking = true
                            scope.launch {
                                runCatching { app.xray.schemes(r.entry.apkPaths) }
                                    .onSuccess { schemes = it }.onFailure { schemeError = it.message ?: "Check failed" }
                                checking = false
                            }
                        }.padding(horizontal = 16.dp, vertical = 9.dp),
                )
                schemeError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = pal.high) }
            }
        }
    }
}

@Composable
private fun CertBlock(c: CertInfo, label: String?) {
    val pal = LocalPalette.current
    val ctx = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val cn = Regex("CN=([^,]+)").find(c.subject)?.groupValues?.get(1)
    val org = Regex("O=([^,]+)").find(c.subject)?.groupValues?.get(1)
    val now = System.currentTimeMillis()
    val copy = { t: String, v: String -> scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(t, v))) }; Toast.makeText(ctx, "$t copied", Toast.LENGTH_SHORT).show() }
    Column(Modifier.padding(top = 8.dp)) {
        if (label != null) Pill(label, pal.accent2)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Text(cn ?: org ?: "Unnamed signer", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (c.isDebugCert) Pill("Debug key", pal.high) else if (c.selfSigned) Pill("Self-signed", pal.muted)
        }
        if (org != null && org != cn) Text(org, style = MaterialTheme.typography.bodySmall, color = pal.muted)
        KeyValue("Valid", "${formatDate(c.notBefore)} → ${formatDate(c.notAfter)}" + if (now > c.notAfter) "  (expired)" else "")
        KeyValue("Algorithm", "${c.sigAlg} · ${c.keyAlg} ${if (c.keyBits > 0) "${c.keyBits}-bit" else ""}")
        KeyValue("Serial", c.serial, mono = true)
        KeyValue("SHA-256", c.sha256, mono = true) { copy("SHA-256", c.sha256) }
        KeyValue("SHA-1", c.sha1, mono = true) { copy("SHA-1", c.sha1) }
        KeyValue("Subject", c.subject, mono = true)
        if (!c.selfSigned) KeyValue("Issuer", c.issuer, mono = true)
    }
}

@Composable
private fun ComponentsCard(r: XrayReport) {
    val pal = LocalPalette.current
    var open by remember { mutableStateOf<ComponentType?>(null) }
    Card {
        SectionTitle("App parts", Hints.components, Icons.Rounded.Apps)
        Spacer(Modifier.height(8.dp))
        ComponentType.entries.forEach { t ->
            val list = r.components.filter { it.type == t }
            val exposed = list.count { it.openToOtherApps }
            val off = list.count { !it.enabled }
            Column {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(enabled = list.isNotEmpty()) { open = if (open == t) null else t }.padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(t.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    if (exposed > 0) { Pill("$exposed open", if (t == ComponentType.ACTIVITY) pal.low else pal.medium); Spacer(Modifier.width(6.dp)) }
                    if (off > 0) { Pill("$off off", pal.muted); Spacer(Modifier.width(6.dp)) }
                    Pill("${list.size}", pal.muted)
                    if (list.isNotEmpty()) Icon(if (open == t) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = pal.muted)
                }
                AnimatedVisibility(open == t, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                    Column(Modifier.padding(start = 4.dp, bottom = 6.dp)) {
                        // Every open part is always listed (first); closed ones fill the rest up to 150.
                        val ordered = list.sortedByDescending { it.openToOtherApps }
                        val shownParts = ordered.take(maxOf(150, list.count { it.openToOtherApps }))
                        shownParts.forEach { c ->
                            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(6.dp).background(if (c.openToOtherApps) pal.medium else pal.muted.copy(alpha = 0.4f), CircleShape))
                                Spacer(Modifier.width(8.dp))
                                Text(c.name.removePrefix(r.entry.packageName) + when { !c.enabled -> "  (off)"; c.type == ComponentType.PROVIDER && c.openToOtherApps -> "  (${c.access})"; else -> "" }, fontFamily = FontFamily.Monospace, fontSize = 11.sp,
                                    color = if (c.enabled) MaterialTheme.colorScheme.onSurface else pal.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (list.size > shownParts.size) Text("+ ${list.size - shownParts.size} more, none of them open to other apps", fontSize = 11.sp, color = pal.muted)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NativeCard(r: XrayReport) {
    val pal = LocalPalette.current
    var expanded by remember { mutableStateOf(false) }
    Card {
        SectionTitle("Native libraries", Hints.nativeLibs, Icons.Rounded.Memory, trailing = { Pill("${r.nativeLibs.size}", pal.muted) })
        if (r.nativeLibs.isEmpty()) { Text("None — this app is pure Java/Kotlin code.", style = MaterialTheme.typography.bodyMedium, color = pal.muted, modifier = Modifier.padding(top = 6.dp)); return@Card }
        val abis = r.nativeLibs.groupBy { it.abi }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
            abis.forEach { (abi, libs) -> Pill("$abi · ${libs.size}", if (abi == "arm64-v8a") pal.accent else pal.muted) }
        }
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            r.nativeLibs.distinctBy { it.name }.forEach { l ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text(l.name, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(formatSize(l.size), fontSize = 11.sp, color = pal.muted)
                }
            }
        }
        ExpandToggle(expanded, r.nativeLibs.distinctBy { it.name }.size) { expanded = !expanded }
    }
}

@Composable
private fun FilesCard(r: XrayReport) {
    val pal = LocalPalette.current
    Card {
        SectionTitle("APK files", if (r.splits.size > 1) Hints.splitApp else null, Icons.Rounded.FolderZip)
        Spacer(Modifier.height(6.dp))
        r.splits.forEach { s ->
            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Pill(if (s.name == "base") "BASE" else "SPLIT", if (s.name == "base") pal.accent else pal.accent2)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(File(s.path).name, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, color = pal.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(formatSize(s.size), fontSize = 12.sp, color = pal.muted)
            }
        }
    }
}

@Composable
private fun DetailsCard(r: XrayReport, scan: SdkScan?) {
    val e = r.entry
    Card {
        SectionTitle("Details", null, Icons.Rounded.Info)
        Spacer(Modifier.height(4.dp))
        KeyValue("Package", e.packageName, mono = true)
        KeyValue("Version", "${e.versionName} (${e.versionCode})")
        KeyValue("Minimum Android", XrayAnalyzer.sdkName(e.minSdk))
        KeyValue("Target Android", XrayAnalyzer.sdkName(e.targetSdk))
        r.compileSdk?.let { KeyValue("Built with", XrayAnalyzer.sdkName(it)) }
        if (!r.isArchive) {
            KeyValue("Installed", formatDateTime(e.firstInstall))
            KeyValue("Last updated", formatDateTime(e.lastUpdate))
            r.installer?.let { KeyValue("Installed by", it) }
            r.uid?.let { KeyValue("User ID", it.toString()) }
            r.dataDir?.let { KeyValue("Data folder", it, mono = true) }
        }
        KeyValue("Code files", "${r.dexCount} dex" + (scan?.let { " · ${"%,d".format(it.classCount)} classes" } ?: ""))
        KeyValue("Total size", formatSize(e.sizeBytes))
        KeyValue("Internet", if (e.hasInternet) "Yes — can go online" else "No — fully offline")
    }
}

@Composable
private fun ErrorCard(msg: String) {
    val pal = LocalPalette.current
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Warning, null, tint = pal.high)
            Spacer(Modifier.width(10.dp))
            Text("Couldn't X-ray this app", style = MaterialTheme.typography.titleMedium)
        }
        Text(msg, style = MaterialTheme.typography.bodyMedium, color = pal.muted, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun LoadingCards() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Shimmer(Modifier.fillMaxWidth().height(70.dp).clip(RoundedCornerShape(18.dp)))
        Shimmer(Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(22.dp)))
        Shimmer(Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(22.dp)))
    }
}
