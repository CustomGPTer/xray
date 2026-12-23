// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.watchlist

import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material3.IconButton
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jonjackson.xray.core.pack.NameRow
import com.jonjackson.xray.ui.MainViewModel
import com.jonjackson.xray.ui.catalogue.CatIcon
import com.jonjackson.xray.ui.catalogue.installs
import com.jonjackson.xray.ui.components.ActionButton
import com.jonjackson.xray.ui.components.Hint
import com.jonjackson.xray.ui.components.LocalApp
import com.jonjackson.xray.ui.components.LocalSettings
import com.jonjackson.xray.ui.components.TipCard
import com.jonjackson.xray.ui.search.ResultRow
import com.jonjackson.xray.ui.theme.LocalPalette

/** Apps you're thinking about getting. X-Ray quietly tells you if one's score changes. */
@Composable
fun WatchlistScreen(vm: MainViewModel, onOpen: (String) -> Unit, onCompare: (String, String) -> Unit, onSearch: () -> Unit) {
    val app = LocalApp.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val pal = LocalPalette.current
    val settings = LocalSettings.current
    val status by app.pack.status.collectAsStateWithLifecycle()
    val rows by produceState(emptyList<Pair<String, NameRow?>>(), settings.watch, status.generated) {
        val names = app.catalogue.names().associateBy { it.pkg }
        value = settings.watch.map { it to names[it] }.sortedBy { it.second?.name?.lowercase() ?: it.first }
    }
    var picking by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(listOf<String>()) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Watchlist", style = MaterialTheme.typography.headlineLarge)
                Text(if (picking) "Pick two apps to compare" else "Apps you're thinking about getting", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (rows.size >= 2) ActionButton(if (picking) "Cancel" else "Compare", if (picking) null else Icons.AutoMirrored.Rounded.CompareArrows) { picking = !picking; picked = emptyList() }
        }
        if (rows.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(Modifier.size(88.dp).background(pal.accent.copy(alpha = 0.10f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Bookmarks, null, tint = pal.accent, modifier = Modifier.size(40.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text("Nothing here yet", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Text("Search for an app, then tap Watch. You'll see its score here, can compare it with another, and get a quiet alert if its score changes.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                ActionButton("Search apps") { onSearch() }
            }
            return@Column
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { TipCard(Hint("tip_watch", "Quiet alerts", "When the daily update changes the score of an app here, X-Ray sends a silent notification, if you've allowed them.")) }
            items(rows, key = { it.first }) { (pkg, r) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (picking) {
                        Icon(if (pkg in picked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (pkg in picked) pal.accent else pal.muted, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Box(Modifier.weight(1f)) {
                        ResultRow({ CatIcon(pkg, 46.dp) }, r?.name ?: pkg, r?.dev?.ifBlank { pkg } ?: pkg, r?.let { installs(it.installs) }, r?.score, null) {
                            if (!picking) onOpen(pkg) else {
                                picked = if (pkg in picked) picked - pkg else (picked + pkg).takeLast(2)
                                if (picked.size == 2) { onCompare(picked[0], picked[1]); picking = false; picked = emptyList() }
                            }
                        }
                    }
                    // Removing is always right here, whether or not the app is installed (an installed app opens its X-ray, which has no watch control).
                    if (!picking) IconButton(onClick = { scope.launch { app.settings.toggleWatch(pkg) } }) {
                        Icon(Icons.Rounded.BookmarkRemove, "Stop watching ${r?.name ?: pkg}", tint = pal.muted)
                    }
                }
            }
        }
    }
    @Suppress("unused") val k = vm
}
