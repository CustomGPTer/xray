// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jonjackson.xray.core.radar.Alerts
import com.jonjackson.xray.core.radar.Change
import com.jonjackson.xray.ui.components.ActionButton
import com.jonjackson.xray.ui.components.AppIcon
import com.jonjackson.xray.ui.components.GlassCard
import com.jonjackson.xray.ui.components.Hint
import com.jonjackson.xray.ui.components.HelpButton
import com.jonjackson.xray.ui.components.LocalApp
import com.jonjackson.xray.ui.components.LocalSettings
import com.jonjackson.xray.ui.components.ScoreRing
import com.jonjackson.xray.ui.components.formatDateTime
import com.jonjackson.xray.ui.theme.LocalPalette
import kotlinx.coroutines.launch

private val radarHint = Hint("help_radar", "Change radar",
    "X-Ray remembers what each of your apps contains. When you install a new app, or an update adds advertising kits, trackers or risky permissions, it shows up here.",
    listOf("Checked a few times a day on this phone, with no internet needed.", "Turn on alerts to get a silent notification as well."))

/** What's changed in your apps lately. */
@Composable
fun ChangesCard(changes: List<Change>, onOpen: (String) -> Unit) {
    if (changes.isEmpty()) return
    val pal = LocalPalette.current
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.TrackChanges, null, tint = pal.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Recent changes", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            HelpButton(radarHint)
        }
        changes.take(5).forEach { c ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onOpen(c.pkg) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(c.pkg, size = 38.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(c.label + if (c.kind == Change.Kind.NEW) " installed" else " updated", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val what = buildList {
                        if (c.kind == Change.Kind.NEW) add(if (c.addedKits.isEmpty()) "no kits found" else "${c.addedKits.size} kit${if (c.addedKits.size == 1) "" else "s"} found")
                        else {
                            if (c.addedKits.isNotEmpty()) add("added ${c.addedKits.take(2).joinToString()}${if (c.addedKits.size > 2) " +${c.addedKits.size - 2}" else ""}")
                            if (c.addedPerms.isNotEmpty()) add("now asks for ${c.addedPerms.take(2).joinToString().lowercase()}")
                            if (c.oldScore != null && c.score != null && c.score != c.oldScore) add("score ${c.oldScore} → ${c.score}")
                        }
                    }.joinToString(" · ")
                    Text(what, fontSize = 12.sp, color = if (c.worse && c.kind == Change.Kind.UPDATED) pal.medium else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    Text(formatDateTime(c.at), fontSize = 10.sp, color = pal.muted)
                }
                ScoreRing(c.score, size = 34.dp)
            }
        }
    }
}

/** Offers quiet alerts once. Android asks the user; nothing happens unless they say yes. */
@Composable
fun AlertsOffer(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val app = LocalApp.current
    val settings = LocalSettings.current
    val pal = LocalPalette.current
    val scope = rememberCoroutineScope()
    var allowed by remember { mutableStateOf(Alerts.allowed(ctx)) }
    val resumed = (ctx as? com.jonjackson.xray.MainActivity)?.resumed?.value ?: 0
    androidx.compose.runtime.LaunchedEffect(resumed) { allowed = Alerts.allowed(ctx) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> allowed = Alerts.allowed(ctx); if (!ok) scope.launch { app.settings.dismissHint("offer_alerts") } }
    if (allowed || Build.VERSION.SDK_INT < 33 || "offer_alerts" in settings.dismissedHints) return
    GlassCard(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.NotificationsActive, null, tint = pal.accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Quiet alerts", style = MaterialTheme.typography.titleMedium)
                Text("A silent notification when a new app is checked, an update adds trackers, or a watched app's score changes. No sound, no buzz.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row {
            ActionButton("Turn on") { ask.launch(Manifest.permission.POST_NOTIFICATIONS) }
            Spacer(Modifier.width(10.dp))
            Text("Not now", color = pal.muted, style = MaterialTheme.typography.labelLarge, modifier = Modifier.align(Alignment.CenterVertically).clickable { scope.launch { app.settings.dismissHint("offer_alerts") } }.padding(10.dp))
        }
    }
}
