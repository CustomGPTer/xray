// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.compare

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jonjackson.xray.core.score.PrivacyScoring
import com.jonjackson.xray.ui.MainViewModel
import com.jonjackson.xray.ui.catalogue.CatIcon
import com.jonjackson.xray.ui.components.AppIcon
import com.jonjackson.xray.ui.components.GlassCard
import com.jonjackson.xray.ui.components.LocalApp
import com.jonjackson.xray.ui.components.ScoreRing
import com.jonjackson.xray.ui.theme.LocalPalette

/** What we know about one side of the comparison. Null means "not known". */
data class CompareItem(
    val pkg: String, val name: String, val installed: Boolean, val score: Int?, val ads: Int?, val trackers: Int?,
    val high: Int?, val medium: Int?, val sharesWith: Int?, val source: String, val archivePath: String? = null,
)

/** Two apps side by side. The better figure in each row is lit up. */
@Composable
fun CompareScreen(a: String, b: String, vm: MainViewModel, onBack: () -> Unit) {
    val app = LocalApp.current
    val pal = LocalPalette.current
    val apps by vm.apps.collectAsStateWithLifecycle()
    val scores by vm.scores.collectAsStateWithLifecycle()
    val scans by vm.scans.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    suspend fun item(p: String): CompareItem {
        // A checked file ("file:<id>"): everything is worked out from the file itself.
        if (p.startsWith("file:")) {
            val f = recent.firstOrNull { it.id == p.removePrefix("file:") } ?: app.files.fetchedItem(p.removePrefix("file:"))
                ?: return CompareItem(p, "File no longer here", false, null, null, null, null, null, null, "Removed from Recent")
            return runCatching {
                val r = app.xray.analyseArchive(f.basePath, f.splitPaths)
                val sc = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.jonjackson.xray.core.scan.SdkScanEngine.scan(r.entry.apkPaths.map { java.io.File(it) }) }
                val done = sc.complete
                CompareItem(p, r.entry.label, false, if (done) com.jonjackson.xray.core.xray.PrivacyScore.compute(r, sc).score else null,
                    sc.ads.size.takeIf { done }, sc.trackers.size.takeIf { done },
                    r.perms.count { it.desc.risk == com.jonjackson.xray.core.perm.Risk.HIGH }, r.perms.count { it.desc.risk == com.jonjackson.xray.core.perm.Risk.MEDIUM },
                    null, if (done) "Checked from the file" else "File check didn't finish", f.basePath)
            }.getOrElse { CompareItem(p, f.displayName, false, null, null, null, null, null, null, "Couldn't read the file") }
        }
        val inst = apps?.firstOrNull { it.packageName == p }
        val sc = scans[p]
        val e = app.catalogue.entry(p)
        if (inst != null && scores[p] != null) {
            // Permission counts come from this phone's own copy, not the catalogue's (which may be another version).
            val r = runCatching { app.xray.analyseInstalled(p) }.getOrNull()
            return CompareItem(p, inst.label, true, scores[p], sc?.ads?.size?.takeIf { sc.complete }, sc?.trackers?.size?.takeIf { sc.complete },
                r?.perms?.count { it.desc.risk == com.jonjackson.xray.core.perm.Risk.HIGH } ?: inst.riskyPermCount,
                r?.perms?.count { it.desc.risk == com.jonjackson.xray.core.perm.Risk.MEDIUM },
                e?.dataSafety?.shared?.size, "Checked on this phone")
        }
        val (h, m) = e?.let { PrivacyScoring.permCounts(it.perms) } ?: (null to null)
        // An F-Droid listing has had no code check, so its kit counts are unknown rather than zero.
        val kitsKnown = e?.score != null && e.source != "fdroid"
        return CompareItem(p, e?.name ?: app.catalogue.row(p)?.name ?: p, false, e?.score, e?.ads?.size?.takeIf { kitsKnown }, e?.trackers?.size?.takeIf { kitsKnown },
            h, m, e?.dataSafety?.shared?.size, when (e?.source) { "own" -> "X-Ray's own scan"; "exodus" -> "Exodus Privacy report"; "fdroid" -> "F-Droid listing (code not checked)"; else -> "Not checked yet" })
    }
    val pair by produceState<Pair<CompareItem, CompareItem>?>(null, a, b, scores, recent) { value = item(a) to item(b) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Spacer(Modifier.width(12.dp))
            Text("Compare", style = MaterialTheme.typography.titleLarge)
        }
        val p = pair ?: return@Column
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassCard(Modifier.fillMaxWidth()) {
                Row {
                    listOf(p.first, p.second).forEach { c ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (c.archivePath != null) AppIcon(c.pkg, c.archivePath, size = 64.dp) else if (c.installed) AppIcon(c.pkg, size = 64.dp) else CatIcon(c.pkg, 64.dp)
                            Spacer(Modifier.height(8.dp))
                            Text(c.name, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(8.dp))
                            ScoreRing(c.score, size = 72.dp, stroke = 6.dp)
                            Spacer(Modifier.height(4.dp))
                            Text(c.score?.let(PrivacyScoring::grade) ?: "Not checked yet", color = c.score?.let { if (it >= 70) pal.ok else if (it >= 50) pal.medium else pal.high } ?: pal.muted, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Row2("Privacy score", p.first.score, p.second.score, higherIsBetter = true)
                Row2("Advertising kits", p.first.ads, p.second.ads)
                Row2("Trackers", p.first.trackers, p.second.trackers)
                Row2("High-risk permissions", p.first.high, p.second.high)
                Row2("Medium-risk permissions", p.first.medium, p.second.medium)
                Row2("Data types shared (developer says)", p.first.sharesWith, p.second.sharesWith)
                Spacer(Modifier.height(10.dp))
                Row {
                    Text(p.first.source, fontSize = 11.sp, color = pal.muted, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                    Text(p.second.source, fontSize = 11.sp, color = pal.muted, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                }
            }
            Text("Lower is better for everything except the score. A dash means it isn't known yet.", style = MaterialTheme.typography.bodySmall, color = pal.muted)
        }
    }
}

@Composable
private fun Row2(label: String, a: Int?, b: Int?, higherIsBetter: Boolean = false) {
    val pal = LocalPalette.current
    val best = if (a == null || b == null || a == b) null else if ((a > b) == higherIsBetter) 0 else 1
    Column(Modifier.padding(vertical = 8.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Row {
            listOf(a, b).forEachIndexed { i, v ->
                Box(Modifier.weight(1f).padding(horizontal = 6.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (best == i) pal.ok.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh).padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                    Text(v?.toString() ?: "–", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = if (best == i) pal.ok else if (best != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    @Suppress("unused") val k = Color.Transparent
}
