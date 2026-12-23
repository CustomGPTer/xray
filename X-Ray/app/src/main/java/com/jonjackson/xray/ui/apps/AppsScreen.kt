// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.apps

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Adb
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SouthEast
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jonjackson.xray.core.apps.AppEntry
import com.jonjackson.xray.core.files.ApkFiles
import com.jonjackson.xray.core.scan.SdkScan
import com.jonjackson.xray.core.xray.XrayAnalyzer
import com.jonjackson.xray.data.AppScope
import com.jonjackson.xray.data.SortBy
import com.jonjackson.xray.ui.AppFilter
import com.jonjackson.xray.ui.MainViewModel
import com.jonjackson.xray.ui.components.AppIcon
import com.jonjackson.xray.ui.components.Hints
import com.jonjackson.xray.ui.components.LocalApp
import com.jonjackson.xray.ui.components.Pill
import com.jonjackson.xray.ui.components.ScoreRing
import com.jonjackson.xray.ui.components.Shimmer
import com.jonjackson.xray.ui.components.TipCard
import com.jonjackson.xray.ui.components.formatSize
import com.jonjackson.xray.ui.components.shared
import com.jonjackson.xray.ui.theme.LocalPalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AppsScreen(vm: MainViewModel, listState: LazyListState, onEdit: (AppEntry) -> Unit = {}, onOpen: (AppEntry) -> Unit) {
    val scores by vm.scores.collectAsStateWithLifecycle()
    val summary by vm.summary.collectAsStateWithLifecycle()
    val changes by vm.changes.collectAsStateWithLifecycle()
    val all by vm.apps.collectAsStateWithLifecycle()
    val visible by vm.visible.collectAsStateWithLifecycle()
    val scans by vm.scans.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val l by vm.list.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    // The field stays open whenever a search is still filtering the list, even after leaving and coming back.
    var searchOpen by remember { mutableStateOf(false) }
    val searching = searchOpen || l.query.isNotBlank()
    var sortSheet by remember { mutableStateOf(false) }
    var actionsFor by remember { mutableStateOf<AppEntry?>(null) }
    val pal = LocalPalette.current

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // Header
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            com.jonjackson.xray.ui.components.ThemeToggle()
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("My phone", style = MaterialTheme.typography.headlineLarge)
                val count = all?.size ?: 0
                val sub = when {
                    all == null -> "Reading installed apps…"
                    progress.running -> "$count installed  ·  scanning ${progress.done}/${progress.total}"
                    else -> "$count installed  ·  ${visible.size} shown"
                }
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HeaderButton(if (searching) Icons.Rounded.Close else Icons.Rounded.Search, if (searching) "Close search" else "Search") {
                if (searching) { vm.setQuery(""); searchOpen = false } else searchOpen = true
            }
            Spacer(Modifier.width(6.dp))
            HeaderButton(Icons.AutoMirrored.Rounded.Sort, "Sort") { sortSheet = true }
        }

        AnimatedVisibility(searching, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            SearchField(l.query, vm::setQuery)
        }

        Spacer(Modifier.height(12.dp))
        ScopeSelector(l.scope, all, vm::setScope, Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(10.dp))

        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AppFilter.entries.toList(), key = { it.name }) { f ->
                val on = f in l.filters
                FilterChip(
                    selected = on, onClick = { vm.toggleFilter(f) },
                    label = { Text(f.label) },
                    leadingIcon = { if (on) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp)) },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = pal.accent.copy(alpha = 0.18f), selectedLabelColor = pal.accent,
                        selectedLeadingIconColor = pal.accent,
                    ),
                    modifier = Modifier.animateItem(),
                )
            }
        }

        // scan progress line
        Box(Modifier.fillMaxWidth().padding(top = 10.dp).height(2.dp)) {
            androidx.compose.animation.AnimatedVisibility(progress.running, enter = fadeIn(), exit = fadeOut()) {
                BoxWithConstraints(Modifier.fillMaxWidth().height(2.dp)) {
                    val w by animateDpAsState(maxWidth * progress.fraction, spring(stiffness = Spring.StiffnessLow), label = "p")
                    Box(Modifier.width(w).fillMaxHeight().background(Brush.horizontalGradient(listOf(pal.accent, pal.accent2))))
                }
            }
        }

        PullToRefreshBox(isRefreshing = refreshing, onRefresh = { vm.load(force = true) }, modifier = Modifier.fillMaxSize()) {
            when {
                all == null -> LoadingList()
                visible.isEmpty() -> EmptyState(l.filters.isNotEmpty() || l.query.isNotBlank(), progress.running && (AppFilter.ADS in l.filters || AppFilter.TRACKERS in l.filters)) { vm.clearFilters(); vm.setQuery("") }
                else -> LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (l.query.isBlank() && l.filters.isEmpty()) item(key = "phone") {
                        com.jonjackson.xray.ui.home.PhoneScoreCard(summary, progress, onOpen = onOpen, modifier = Modifier.animateItem())
                    }
                    if (l.query.isBlank() && l.filters.isEmpty()) {
                        item(key = "alerts") { com.jonjackson.xray.ui.home.AlertsOffer(Modifier.animateItem()) }
                        if (changes.isNotEmpty()) item(key = "changes") {
                            com.jonjackson.xray.ui.home.ChangesCard(changes, onOpen = { p -> all?.firstOrNull { it.packageName == p }?.let(onOpen) })
                        }
                    }
                    item(key = "tip") { TipCard(Hints.appsWelcome, Modifier.animateItem()) }
                    if (l.scope != AppScope.USER) item(key = "tip_sys") { TipCard(Hints.systemApp, Modifier.animateItem(), warning = true) }
                    items(visible, key = { it.packageName }) { e ->
                        AppRow(
                            e, scans[e.packageName], scores[e.packageName], scanning = progress.running,
                            onClick = { onOpen(e) }, onLong = { actionsFor = e },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }

    if (sortSheet) SortSheet(l.sort, l.descending, onPick = { s, d -> vm.setSort(s, d) }, onDismiss = { sortSheet = false })
    actionsFor?.let { e -> QuickActionsSheet(e, onOpen = { actionsFor = null; onOpen(e) }, onEdit = { actionsFor = null; onEdit(e) }, onDismiss = { actionsFor = null }) }
}

@Composable
private fun HeaderButton(icon: ImageVector, desc: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Icon(icon, desc, tint = LocalPalette.current.accent, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun SearchField(q: String, onChange: (String) -> Unit) {
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { fr.requestFocus() }
    val pal = LocalPalette.current
    Row(
        Modifier.padding(horizontal = 16.dp).padding(top = 12.dp).fillMaxWidth().height(50.dp)
            .clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, pal.accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp)).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = pal.accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (q.isEmpty()) Text("Search by name or package", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            BasicTextField(
                q, onChange, singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(pal.accent), modifier = Modifier.fillMaxWidth().focusRequester(fr),
            )
        }
    }
}

/** Segmented control with a sliding pill. */
@Composable
fun ScopeSelector(scope: AppScope, all: List<AppEntry>?, onPick: (AppScope) -> Unit, modifier: Modifier = Modifier) {
    val pal = LocalPalette.current
    val items = listOf(AppScope.USER, AppScope.SYSTEM, AppScope.ALL)
    val counts = mapOf(
        AppScope.USER to (all?.count { !it.isSystem } ?: 0),
        AppScope.SYSTEM to (all?.count { it.isSystem } ?: 0),
        AppScope.ALL to (all?.size ?: 0),
    )
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(
        modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer).border(1.dp, pal.cardBorder, RoundedCornerShape(16.dp)).padding(4.dp),
    ) {
        val seg = maxWidth / items.size
        val x by animateDpAsState(seg * items.indexOf(scope), spring(dampingRatio = 0.75f, stiffness = 500f), label = "seg")
        Box(
            Modifier.offset(x = x).width(seg).fillMaxHeight().clip(RoundedCornerShape(12.dp))
                .background(Brush.horizontalGradient(listOf(pal.accent.copy(alpha = 0.26f), pal.accent2.copy(alpha = 0.18f))))
                .border(1.dp, pal.accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
        )
        Row(Modifier.fillMaxSize()) {
            items.forEach { s ->
                val sel = s == scope
                val c by animateColorAsState(if (sel) pal.accent else MaterialTheme.colorScheme.onSurfaceVariant, label = "c")
                Row(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp))
                        .combinedClickable(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onPick(s) }),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(s.label, color = c, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.width(6.dp))
                    Text("${counts[s]}", color = c.copy(alpha = 0.7f), fontSize = 11.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AppRow(e: AppEntry, scan: SdkScan?, score: Int?, scanning: Boolean, onClick: () -> Unit, onLong: () -> Unit, modifier: Modifier = Modifier) {
    val pal = LocalPalette.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, pal.cardBorder, shape)
            .combinedClickable(onClick = onClick, onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onLong() })
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(e.packageName, size = 52.dp, modifier = Modifier.shared("icon-${e.packageName}"))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(e.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (!e.enabled) { Spacer(Modifier.width(6.dp)); Pill("Off", pal.muted) }
            }
            Text(e.packageName, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(7.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Pill("v${e.versionName.take(14)}", pal.muted)
                Pill("Android ${XrayAnalyzer.sdkShort(e.targetSdk)}", if (e.targetSdk < 30) pal.medium else pal.low)
                if (e.isSplit) Pill("Split ×${e.splitCount + 1}", pal.accent2, icon = Icons.Rounded.Layers)
                when {
                    scan != null -> {
                        if (scan.ads.isNotEmpty()) Pill("${scan.ads.size} ad kit${if (scan.ads.size == 1) "" else "s"}", pal.high, icon = Icons.Rounded.Campaign)
                        if (scan.trackers.isNotEmpty()) Pill("${scan.trackers.size} tracker${if (scan.trackers.size == 1) "" else "s"}", pal.medium, icon = Icons.Rounded.Radar)
                        // "No ads or trackers" only after a finished check; an unfinished one says so.
                        if (!scan.complete) Pill("Check unfinished", pal.medium, icon = Icons.Rounded.Warning)
                        else if (scan.ads.isEmpty() && scan.trackers.isEmpty()) Pill("No ads or trackers", pal.ok, icon = Icons.Rounded.Shield)
                    }
                    scanning -> Shimmer(Modifier.width(92.dp).height(18.dp).clip(RoundedCornerShape(50)))
                }
                if (e.riskyPermCount > 0) Pill("${e.riskyPermCount} risky", pal.high, icon = Icons.Rounded.Warning)
                if (e.debuggable) Pill("Debug", pal.high, icon = Icons.Rounded.Adb)
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            ScoreRing(score)
            Spacer(Modifier.height(6.dp))
            Text(formatSize(e.sizeBytes), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LoadingList() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(7) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(12.dp)) {
                Shimmer(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)))
                Spacer(Modifier.width(12.dp))
                Column {
                    Shimmer(Modifier.width(160.dp).height(16.dp).clip(RoundedCornerShape(6.dp)))
                    Spacer(Modifier.height(8.dp))
                    Shimmer(Modifier.width(220.dp).height(12.dp).clip(RoundedCornerShape(6.dp)))
                    Spacer(Modifier.height(8.dp))
                    Shimmer(Modifier.width(120.dp).height(14.dp).clip(RoundedCornerShape(50)))
                }
            }
        }
    }
}

@Composable
private fun EmptyState(filtered: Boolean, waitingForScan: Boolean, onClear: () -> Unit) {
    val pal = LocalPalette.current
    Column(Modifier.fillMaxSize().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(84.dp).background(pal.accent.copy(alpha = 0.10f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.SearchOff, null, tint = pal.accent, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(if (filtered) "Nothing matches" else "No apps here", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                waitingForScan -> "Apps are still being scanned for ads and trackers — more will appear as the scan finishes."
                filtered -> "Try removing a filter or changing your search."
                else -> "Pull down to refresh."
            },
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (filtered) {
            Spacer(Modifier.height(16.dp))
            Text("Clear filters", color = pal.accent, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clip(RoundedCornerShape(50)).combinedClickableCompat(onClear).padding(horizontal = 16.dp, vertical = 10.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableCompat(onClick: () -> Unit) = this.then(Modifier.combinedClickable(onClick = onClick))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortSheet(current: SortBy, desc: Boolean, onPick: (SortBy, Boolean) -> Unit, onDismiss: () -> Unit) {
    val pal = LocalPalette.current
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true), containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            Text("Sort apps", style = MaterialTheme.typography.titleLarge)
            Text("Tap the same option again to reverse the order.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            SortBy.entries.forEach { s ->
                val sel = s == current
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(if (sel) pal.accent.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent)
                        .combinedClickableCompat { onPick(s, if (sel) !desc else false) }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(s.label, style = MaterialTheme.typography.bodyLarge, color = if (sel) pal.accent else MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    if (sel) Icon(if (desc) Icons.Rounded.NorthEast else Icons.Rounded.SouthEast, if (desc) "Reversed" else "Normal", tint = pal.accent)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickActionsSheet(e: AppEntry, onOpen: () -> Unit, onEdit: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val pal = LocalPalette.current
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(if (e.isSplit) "application/octet-stream" else "application/vnd.android.package-archive")) { uri ->
        if (uri != null) scope.launch {
            runCatching { app.files.export(e, uri) }
                .onSuccess { Toast.makeText(ctx, "Saved ${ApkFiles.exportName(e)}", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(ctx, "Couldn't save: ${it.message}", Toast.LENGTH_LONG).show() }
            onDismiss()
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true), containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(e.packageName, size = 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(e.label, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(e.packageName, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            Spacer(Modifier.height(14.dp))
            Action(Icons.Rounded.Radar, "X-ray this app", "Permissions, ads, trackers, signature and security") { onOpen() }
            Action(Icons.Rounded.Download, if (e.isSplit) "Save as .apks bundle" else "Save APK", "Copy the installed app to a file") {
                saver.launch(ApkFiles.exportName(e))
            }
            Action(Icons.Rounded.Edit, "Edit in APK Editor", "Remove ads, trackers or permissions in a copy") { onEdit() }
            ctx.packageManager.getLaunchIntentForPackage(e.packageName)?.let { li ->
                Action(Icons.Rounded.PlayArrow, "Open app", null) { ctx.startActivity(li); onDismiss() }
            }
            Action(Icons.Rounded.Info, "Android app info", "Storage, battery, permissions and uninstall") {
                ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${e.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                onDismiss()
            }
            Action(Icons.Rounded.ContentCopy, "Copy package name", e.packageName) {
                scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("package", e.packageName))) }
                Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show(); onDismiss()
            }
            if (e.isSplit) {
                Spacer(Modifier.height(8.dp))
                Text("Split apps are saved as one .apks file containing every piece.", style = MaterialTheme.typography.bodySmall, color = pal.muted)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Action(icon: ImageVector, title: String, sub: String?, enabled: Boolean = true, onClick: () -> Unit) {
    val pal = LocalPalette.current
    val alpha = if (enabled) 1f else 0.45f
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .then(if (enabled) Modifier.combinedClickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).background(pal.accent.copy(alpha = 0.12f * alpha), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = pal.accent.copy(alpha = alpha), modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha))
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
