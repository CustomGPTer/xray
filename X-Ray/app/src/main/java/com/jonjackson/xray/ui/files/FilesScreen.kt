// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.files

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jonjackson.xray.core.files.ImportedApk
import com.jonjackson.xray.ui.MainViewModel
import com.jonjackson.xray.ui.components.AppIcon
import com.jonjackson.xray.ui.components.Hints
import com.jonjackson.xray.ui.components.LocalApp
import com.jonjackson.xray.ui.components.Pill
import com.jonjackson.xray.ui.components.TipCard
import com.jonjackson.xray.ui.components.formatDateTime
import com.jonjackson.xray.ui.components.formatSize
import com.jonjackson.xray.ui.components.shared
import com.jonjackson.xray.ui.theme.LocalPalette
import kotlinx.coroutines.launch

val OPEN_TYPES = arrayOf(
    "application/vnd.android.package-archive", "application/octet-stream", "application/zip",
    "application/x-zip-compressed", "application/vnd.apkm", "application/xapk-package-archive", "*/*",
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FilesScreen(vm: MainViewModel, importing: Boolean, onPick: (android.net.Uri) -> Unit, onOpen: (ImportedApk) -> Unit) {
    val recent by vm.recent.collectAsStateWithLifecycle()
    val pal = LocalPalette.current
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf<ImportedApk?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onPick(uri) }

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.padding(start = 4.dp, top = 0.dp, bottom = 4.dp)) {
                Text("Search", style = MaterialTheme.typography.headlineLarge)
                Text("Check apps before you install them", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { DropZone(importing) { picker.launch(OPEN_TYPES) } }
        item { TipCard(Hints.filesWelcome) }
        item { StageCard() }
        if (recent.isNotEmpty()) {
            item {
                Row(Modifier.padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Recent", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("${recent.size}", color = pal.muted, style = MaterialTheme.typography.labelLarge)
                }
            }
            items(recent, key = { it.id }) { f ->
                Row(
                    Modifier.animateItem().fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(1.dp, pal.cardBorder, RoundedCornerShape(20.dp))
                        .combinedClickable(onClick = { onOpen(f) }, onLongClick = { confirmDelete = f })
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(f.packageName ?: f.id, f.basePath, size = 48.dp, modifier = Modifier.shared("icon-${f.basePath}"))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(f.label ?: f.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(f.displayName, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = pal.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(5.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Pill(f.format, pal.accent)
                            Pill(formatSize(f.sizeBytes), pal.muted)
                            if (f.splitPaths.isNotEmpty()) Pill("${f.splitPaths.size + 1} APKs", pal.accent2)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        IconButton(onClick = { confirmDelete = f }) { Icon(Icons.Rounded.Delete, "Remove", tint = pal.muted) }
                        Text(formatDateTime(f.importedAt), fontSize = 10.sp, color = pal.muted)
                    }
                }
            }
        }
    }

    confirmDelete?.let { f ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Remove from recent?") },
            text = { Text("This deletes X-Ray's private copy of \"${f.displayName}\". The original file on your phone isn't touched.") },
            confirmButton = { TextButton(onClick = { scope.launch { app.files.forget(f.id); vm.refreshRecent() }; confirmDelete = null }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
internal fun DropZone(busy: Boolean, onClick: () -> Unit) {
    val pal = LocalPalette.current
    val t = rememberInfiniteTransition(label = "dz")
    val phase by t.animateFloat(0f, 40f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "ph")
    val glow by t.animateFloat(0.10f, 0.22f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "g")
    Box(
        Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(pal.accent.copy(alpha = glow), pal.accent2.copy(alpha = glow * 0.7f))))
            .clickable(enabled = !busy, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().padding(10.dp)) {
            drawRoundRect(pal.accent.copy(alpha = 0.7f), cornerRadius = CornerRadius(20.dp.toPx()),
                style = Stroke(1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), phase)))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(62.dp).background(pal.accent.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
                if (busy) CircularProgressIndicator(Modifier.size(30.dp), color = pal.accent, strokeWidth = 3.dp)
                else Icon(Icons.Rounded.FileOpen, null, tint = pal.accent, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(if (busy) "Unpacking…" else "Check an APK file", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(".apk", ".apks", ".xapk", ".apkm").forEach { Pill(it, pal.accent) }
            }
            Spacer(Modifier.height(6.dp))
            Text("Copied privately — the original is never changed", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

/** What the Search tab gains in Stage 3. */
@Composable
private fun StageCard() {
    val pal = LocalPalette.current
    com.jonjackson.xray.ui.components.GlassCard(Modifier.fillMaxWidth()) {
        Text("Coming in Stage 3", style = MaterialTheme.typography.titleMedium, color = pal.accent)
        Spacer(Modifier.height(6.dp))
        listOf(
            "Search 5,000 popular apps by name, offline",
            "Paste or share a Play Store, APKPure, APKMirror, F-Droid, Uptodown, Galaxy Store or Aptoide link",
            "Apps not in the daily pack are fetched, checked and deleted on this phone",
        ).forEach {
            Row(Modifier.padding(vertical = 3.dp)) {
                Box(Modifier.padding(top = 7.dp).size(5.dp).background(pal.accent, CircleShape))
                Spacer(Modifier.width(10.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
