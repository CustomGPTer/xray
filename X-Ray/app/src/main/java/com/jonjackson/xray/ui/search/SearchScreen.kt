// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.search

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jonjackson.xray.core.apps.AppEntry
import com.jonjackson.xray.core.files.ImportedApk
import com.jonjackson.xray.core.links.LinkTarget
import com.jonjackson.xray.core.links.StoreLinks
import com.jonjackson.xray.core.pack.NameRow
import com.jonjackson.xray.core.pack.PackWorker
import com.jonjackson.xray.ui.MainViewModel
import com.jonjackson.xray.ui.catalogue.CatIcon
import com.jonjackson.xray.ui.catalogue.installs
import com.jonjackson.xray.ui.components.ActionButton
import com.jonjackson.xray.ui.components.AppIcon
import com.jonjackson.xray.ui.components.GlassCard
import com.jonjackson.xray.ui.components.Hints
import com.jonjackson.xray.ui.components.LocalApp
import com.jonjackson.xray.ui.components.LocalSettings
import com.jonjackson.xray.ui.components.Pill
import com.jonjackson.xray.ui.components.ScoreRing
import com.jonjackson.xray.ui.components.TipCard
import com.jonjackson.xray.ui.components.formatDateTime
import com.jonjackson.xray.ui.components.formatSize
import com.jonjackson.xray.ui.files.DropZone
import com.jonjackson.xray.ui.files.OPEN_TYPES
import com.jonjackson.xray.ui.theme.LocalPalette
import kotlinx.coroutines.launch

/** Search before you install: everything is searched on the phone, so nobody can see what you looked up. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    vm: MainViewModel, importing: Boolean, onPick: (android.net.Uri) -> Unit, onOpenFile: (ImportedApk) -> Unit,
    onOpenCatalogue: (String) -> Unit, onOpenInstalled: (AppEntry) -> Unit, initialQuery: String = "",
) {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val pal = LocalPalette.current
    val settings = LocalSettings.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    var q by rememberSaveable { mutableStateOf(initialQuery) }
    LaunchedEffect(initialQuery) { if (initialQuery.isNotBlank()) q = initialQuery }
    val packStatus by app.pack.status.collectAsStateWithLifecycle()
    val installed by vm.apps.collectAsStateWithLifecycle()
    val scores by vm.scores.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val results by produceState(emptyList<NameRow>(), q, packStatus.generated) { value = app.catalogue.search(q) }
    val popular by produceState(emptyList<NameRow>(), packStatus.generated) { value = app.catalogue.names().filter { it.score != null }.take(10) }
    val mineHits = remember(q, installed) {
        val t = q.trim().lowercase()
        if (t.isEmpty()) emptyList() else installed.orEmpty().filter { !it.isSystem && (it.label.lowercase().contains(t) || it.packageName.contains(t)) }.take(4)
    }
    var confirmDelete by remember { mutableStateOf<ImportedApk?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onPick(uri) }
    val installedSet = remember(installed) { installed.orEmpty().map { it.packageName }.toSet() }

    fun useLink(text: String) {
        when (val t = StoreLinks.read(text)) {
            is LinkTarget.Package -> onOpenCatalogue(t.pkg)
            is LinkTarget.Name -> { q = t.words; Toast.makeText(ctx, "${t.store} links don't include the app's ID, so X-Ray searched its name", Toast.LENGTH_LONG).show() }
            null -> Toast.makeText(ctx, "That isn't a link to an app", Toast.LENGTH_SHORT).show()
        }
    }
    fun paste() = scope.launch {
        val text = clipboard.getClipEntry()?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString()
        if (text.isNullOrBlank()) Toast.makeText(ctx, "Copy a link to an app first", Toast.LENGTH_SHORT).show() else useLink(text)
    }

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(Modifier.padding(start = 4.dp, bottom = 2.dp)) {
                Text("Search", style = MaterialTheme.typography.headlineLarge)
                Text(
                    if (packStatus.apps > 0) "${"%,d".format(packStatus.apps)} apps · searched on this phone" else "Check apps before you install them",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, pal.accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp)).padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = pal.accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (q.isEmpty()) Text("App name, or paste a store link", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                    BasicTextField(q, { v -> if (v.contains("://") || (StoreLinks.isPackage(v.trim()) && v.trim().count { it == '.' } >= 2 && v.length > q.length + 4)) useLink(v) else q = v },
                        singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(pal.accent), modifier = Modifier.fillMaxWidth())
                }
                if (q.isNotEmpty()) IconButton(onClick = { q = "" }) { Icon(Icons.Rounded.Close, "Clear", tint = pal.muted) }
                IconButton(onClick = { paste() }) { Icon(Icons.Rounded.ContentPaste, "Paste a link", tint = pal.accent) }
            }
        }
        if (packStatus.generated.isNullOrBlank()) item {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Today's list isn't on this phone yet", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(if (settings.offline) "Offline mode is on, so only files you already have can be checked." else "Searching needs X-Ray's daily list (about 15 MB). It downloads on Wi-Fi by itself, or now if you like.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!settings.offline) {
                    Spacer(Modifier.height(10.dp))
                    ActionButton(if (packStatus.updating) "Downloading…" else "Download now", busy = packStatus.updating) {
                        scope.launch { app.pack.update(); app.pack.status.value.error?.let { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show() } }
                    }
                }
            }
        }
        if (q.isNotBlank()) {
            if (mineHits.isNotEmpty()) {
                item { Label("On your phone") }
                items(mineHits, key = { "m" + it.packageName }) { e ->
                    ResultRow({ AppIcon(e.packageName, size = 46.dp) }, e.label, e.packageName, null, scores[e.packageName], "On your phone") { onOpenInstalled(e) }
                }
            }
            if (results.isNotEmpty()) item { Label("Apps") }
            items(results, key = { "c" + it.pkg }) { r ->
                ResultRow({ CatIcon(r.pkg, 46.dp) }, r.name, r.dev.ifBlank { r.pkg }, installs(r.installs), r.score, if (r.pkg in installedSet) "Installed" else if (r.fdroid) "F-Droid" else null) { onOpenCatalogue(r.pkg) }
            }
            if (results.isEmpty() && mineHits.isEmpty() && !packStatus.generated.isNullOrBlank()) item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("No match in today's list", style = MaterialTheme.typography.titleMedium)
                    Text("Try the app's exact name, or paste its store link. A link lets X-Ray fetch and check any app, even one that isn't listed.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            item {
                GlassCard(Modifier.fillMaxWidth(), onClick = { paste() }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).background(pal.accent.copy(alpha = 0.14f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Link, null, tint = pal.accent) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Paste a store link", style = MaterialTheme.typography.titleMedium)
                            Text("Or share it to X-Ray from the store", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Rounded.ContentPaste, null, tint = pal.accent)
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Google Play", "APKPure", "APKMirror", "F-Droid", "Uptodown", "Galaxy Store", "Aptoide").forEach { Pill(it, pal.muted) }
                    }
                }
            }
            if (popular.isNotEmpty()) {
                item { Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, top = 6.dp)) { Icon(Icons.Rounded.TrendingUp, null, tint = pal.accent, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Label("Most installed") } }
                items(popular, key = { "p" + it.pkg }) { r ->
                    ResultRow({ CatIcon(r.pkg, 46.dp) }, r.name, r.dev, installs(r.installs), r.score, if (r.pkg in installedSet) "Installed" else null) { onOpenCatalogue(r.pkg) }
                }
            }
            item { Spacer(Modifier.height(4.dp)); DropZone(importing) { picker.launch(OPEN_TYPES) } }
            item { TipCard(Hints.filesWelcome) }
            if (recent.isNotEmpty()) {
                item { Label("Files you checked") }
                items(recent.filter { !it.id.startsWith("f") }, key = { "f" + it.id }) { f ->
                    Row(
                        Modifier.animateItem().fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(1.dp, pal.cardBorder, RoundedCornerShape(20.dp)).combinedClickable(onClick = { onOpenFile(f) }, onLongClick = { confirmDelete = f }).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(f.packageName ?: f.id, f.basePath, size = 46.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(f.label ?: f.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${f.format} · ${formatSize(f.sizeBytes)} · ${formatDateTime(f.importedAt)}", fontSize = 11.sp, color = pal.muted, maxLines = 1)
                        }
                        IconButton(onClick = { confirmDelete = f }) { Icon(Icons.Rounded.Delete, "Remove", tint = pal.muted) }
                    }
                }
            }
        }
    }
    confirmDelete?.let { f ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Remove from the list?") },
            text = { Text("This deletes X-Ray's copy of \"${f.displayName}\". The original file on your phone isn't touched.") },
            confirmButton = { TextButton(onClick = { scope.launch { app.files.forget(f.id); vm.refreshRecent() }; confirmDelete = null }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
        )
    }
    @Suppress("unused") val k = PackWorker
}

@Composable
private fun Label(t: String) = Text(t, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 6.dp))

@Composable
fun ResultRow(icon: @Composable () -> Unit, title: String, sub: String, third: String?, score: Int?, tag: String?, onClick: () -> Unit) {
    val pal = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, pal.cardBorder, RoundedCornerShape(20.dp)).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                tag?.let { Spacer(Modifier.width(6.dp)); Pill(it, if (it == "F-Droid") pal.ok else pal.accent) }
            }
            Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                fontFamily = if (sub.contains('.') && !sub.contains(' ')) FontFamily.Monospace else FontFamily.Default)
            third?.let { Text(it, fontSize = 11.sp, color = pal.muted) }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ScoreRing(score, size = 40.dp)
            if (score == null) Text("not yet", fontSize = 9.sp, color = pal.muted)
        }
    }
}
