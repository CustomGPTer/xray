// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.compare

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jonjackson.xray.ui.MainViewModel
import com.jonjackson.xray.ui.catalogue.CatIcon
import com.jonjackson.xray.ui.catalogue.installs
import com.jonjackson.xray.ui.components.AppIcon
import com.jonjackson.xray.ui.components.LocalApp
import com.jonjackson.xray.ui.components.LocalSettings
import com.jonjackson.xray.ui.search.ResultRow
import com.jonjackson.xray.ui.theme.LocalPalette

/** Pick the second app: your watchlist and your own apps first, or search the daily list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComparePicker(first: String, vm: MainViewModel, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val app = LocalApp.current
    val pal = LocalPalette.current
    val settings = LocalSettings.current
    var q by remember { mutableStateOf("") }
    val apps by vm.apps.collectAsStateWithLifecycle()
    val scores by vm.scores.collectAsStateWithLifecycle()
    val found by produceState(emptyList<com.jonjackson.xray.core.pack.NameRow>(), q) { value = app.catalogue.search(q, 30) }
    val watch by produceState(emptyList<com.jonjackson.xray.core.pack.NameRow>(), settings.watch) {
        val n = app.catalogue.names().associateBy { it.pkg }; value = settings.watch.filter { it != first }.mapNotNull { n[it] }
    }
    val mine = apps.orEmpty().filter { !it.isSystem && it.packageName != first && (q.isBlank() || it.label.contains(q, true)) }.sortedBy { it.label.lowercase() }.take(if (q.isBlank()) 8 else 4)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true), containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text("Compare with…", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 6.dp, bottom = 10.dp))
            Row(
                Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, pal.accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp)).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = pal.accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (q.isEmpty()) Text("Search apps", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    BasicTextField(q, { q = it }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface), cursorBrush = SolidColor(pal.accent), modifier = Modifier.fillMaxWidth())
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(Modifier.heightIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (q.isBlank() && watch.isNotEmpty()) {
                    item { Text("Watchlist", style = MaterialTheme.typography.labelLarge, color = pal.muted) }
                    items(watch, key = { "w" + it.pkg }) { r -> ResultRow({ CatIcon(r.pkg, 42.dp) }, r.name, r.dev, installs(r.installs), r.score, null) { onPick(r.pkg) } }
                }
                if (mine.isNotEmpty()) {
                    item { Text("On your phone", style = MaterialTheme.typography.labelLarge, color = pal.muted) }
                    items(mine, key = { "m" + it.packageName }) { e -> ResultRow({ AppIcon(e.packageName, size = 42.dp) }, e.label, e.packageName, null, scores[e.packageName], null) { onPick(e.packageName) } }
                }
                if (q.isNotBlank()) items(found.filter { it.pkg != first }, key = { "c" + it.pkg }) { r -> ResultRow({ CatIcon(r.pkg, 42.dp) }, r.name, r.dev, installs(r.installs), r.score, null) { onPick(r.pkg) } }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }
}
