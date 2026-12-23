// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.settings

import androidx.compose.runtime.LaunchedEffect
import com.jonjackson.xray.core.links.Links
import com.jonjackson.xray.data.UpdateMode
import com.jonjackson.xray.data.FetchMode
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.jonjackson.xray.ui.components.formatDateTime
import androidx.compose.material.icons.rounded.CloudSync
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jonjackson.xray.BuildConfig
import com.jonjackson.xray.data.Accent
import com.jonjackson.xray.data.AppScope
import com.jonjackson.xray.data.AppSettings
import com.jonjackson.xray.data.ThemeMode
import com.jonjackson.xray.ui.MainViewModel
import com.jonjackson.xray.ui.components.GlassCard
import com.jonjackson.xray.ui.components.LocalApp
import com.jonjackson.xray.ui.components.LocalSettings
import com.jonjackson.xray.ui.components.Pill
import com.jonjackson.xray.ui.components.formatSize
import com.jonjackson.xray.ui.theme.LocalPalette
import com.jonjackson.xray.ui.theme.accentColour
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: MainViewModel) {
    val s = LocalSettings.current
    val app = LocalApp.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val pal = LocalPalette.current
    val set: ((AppSettings) -> AppSettings) -> Unit = { f -> scope.launch { app.settings.update(f) } }
    var workspace by remember { mutableLongStateOf(app.files.workspaceBytes()) }
    var confirmClear by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.padding(start = 4.dp)) {
            Text("Settings", style = MaterialTheme.typography.headlineLarge)
            Text("X-Ray ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Privacy promise
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(pal.ok.copy(alpha = 0.18f), pal.accent.copy(alpha = 0.08f))))
                .border(1.dp, pal.ok.copy(alpha = 0.35f), RoundedCornerShape(22.dp)).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(46.dp).background(pal.ok.copy(alpha = 0.2f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Shield, null, tint = pal.ok)
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text("Your apps never leave this phone", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Every app is checked here, on the phone. X-Ray has no adverts, no trackers, no analytics and no account. It downloads two things: the signed daily update from torusapps.com, and, only when you ask it to check an app that isn't listed, that one app from F-Droid or APKPure (see below).",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Section("Appearance", Icons.Rounded.Palette) {
            Label("Theme")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { m -> Choice(m.label, s.theme == m) { set { it.copy(theme = m) } } }
            }
            Spacer(Modifier.height(14.dp))
            Label("Accent colour")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Accent.entries.forEach { a ->
                    val (c1, c2) = accentColour(a)
                    val sel = s.accent == a && !s.materialYou
                    val ring by animateDpAsState(if (sel) 3.dp else 0.dp, label = "r")
                    Box(
                        Modifier.size(42.dp).clip(CircleShape).border(ring, MaterialTheme.colorScheme.onSurface, CircleShape)
                            .padding(if (sel) 4.dp else 0.dp).clip(CircleShape)
                            .background(Brush.linearGradient(listOf(c1, c2)))
                            .clickable { set { it.copy(accent = a, materialYou = false) } },
                        contentAlignment = Alignment.Center,
                    ) { if (sel) Icon(Icons.Rounded.Check, a.label, tint = Color.Black, modifier = Modifier.size(18.dp)) }
                }
            }
            if (Build.VERSION.SDK_INT >= 31) {
                Spacer(Modifier.height(8.dp))
                Toggle("Match my wallpaper", "Use Material You colours from your wallpaper.", s.materialYou) { v -> set { it.copy(materialYou = v) } }
            }
        }

        Section("Opening screen", Icons.Rounded.PlayCircle) {
            Toggle("Opening animation", "Plays once each time the app starts (2 seconds, tap to skip).", s.openingAnimation) { v -> set { it.copy(openingAnimation = v) } }
        }

        Section("My phone & scanning", Icons.Rounded.Radar) {
            Label("Show first")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(AppScope.USER, AppScope.SYSTEM, AppScope.ALL).forEach { sc -> Choice(sc.label, s.defaultScope == sc) { set { it.copy(defaultScope = sc) } } }
            }
            Spacer(Modifier.height(8.dp))
            Toggle("Scan apps in the background", "Checks every app as soon as you open X-Ray, and new apps for alerts. Turn off to check an app only when you open it; a check already running stops.", s.scanInBackground) { v -> set { it.copy(scanInBackground = v) } }
            ActionRow("Rescan all apps", "Clears saved results and checks everything again, once, even with background scanning off.") {
                vm.rescanAll(); Toast.makeText(ctx, "Checking all apps again…", Toast.LENGTH_SHORT).show()
            }
        }

        Section("Daily update", Icons.Rounded.CloudSync) {
            val st by app.pack.status.collectAsStateWithLifecycle()
            val line = when {
                st.updating -> "Updating now…"
                st.generated.isNullOrBlank() -> "Not downloaded yet."
                else -> "Pack of ${st.date}: ${"%,d".format(st.apps)} apps, ${st.kits} kits." + if (st.checkedAt > 0) " Last checked ${formatDateTime(st.checkedAt)}." else ""
            }
            Text(line, style = MaterialTheme.typography.bodyMedium)
            st.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = pal.medium) }
            Spacer(Modifier.height(12.dp))
            Label("Download it")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                UpdateMode.entries.forEach { m -> Choice(m.label, s.updateMode == m) { set { it.copy(updateMode = m) } } }
            }
            Spacer(Modifier.height(6.dp))
            Toggle("Offline mode", "X-Ray makes no connections at all. Searching before you install then only covers files you already have.", s.offline) { v -> set { it.copy(offline = v) } }
            if (!s.offline) ActionRow("Update now", "Downloads today's pack if there's a newer one.") {
                scope.launch {
                    val got = app.pack.update()
                    val err = app.pack.status.value.error
                    Toast.makeText(ctx, err ?: if (got) "Updated" else "Already up to date", Toast.LENGTH_SHORT).show()
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("One plain download a day from torusapps.com, signed so nobody can tamper with it. Nothing about you or your apps is sent.", style = MaterialTheme.typography.bodySmall, color = pal.muted)
        }

        Section("Checking apps that aren't listed", Icons.Rounded.CloudDownload) {
            Text("When an app isn't in the daily list, X-Ray can fetch it from F-Droid or APKPure, check its code on this phone, then delete it. The store sees this phone download it, like visiting it in a browser.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FetchMode.entries.forEach { m -> Choice(m.label, s.fetchMode == m) { set { it.copy(fetchMode = m) } } }
            }
        }

        Section("Alerts", Icons.Rounded.NotificationsActive) {
            // Checked again after Android's answer and every time X-Ray comes back on screen.
            val resumed = (ctx as? com.jonjackson.xray.MainActivity)?.resumed?.value ?: 0
            var allowed by remember { mutableStateOf(com.jonjackson.xray.core.radar.Alerts.allowed(ctx)) }
            LaunchedEffect(resumed) { allowed = com.jonjackson.xray.core.radar.Alerts.allowed(ctx) }
            val openSystem = {
                runCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)) }
                Unit
            }
            val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
                allowed = com.jonjackson.xray.core.radar.Alerts.allowed(ctx)
                // Android won't ask again after a second "Don't allow": send the user to the system page instead.
                val act = ctx as? android.app.Activity
                if (!ok && act != null && Build.VERSION.SDK_INT >= 33 && !act.shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS)) openSystem()
            }
            if (!allowed) {
                Text("Notifications are off for X-Ray.", style = MaterialTheme.typography.bodyMedium, color = pal.medium)
                ActionRow("Allow quiet notifications", "They never make a sound.") {
                    val needsPermission = Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (needsPermission) ask.launch(android.Manifest.permission.POST_NOTIFICATIONS) else openSystem()
                }
            }
            Toggle("New apps", "When you install an app, X-Ray checks it and tells you its score.", s.notifyNew) { v -> set { it.copy(notifyNew = v) } }
            Toggle("Changes after updates", "When an update adds advertising kits, trackers or risky permissions.", s.notifyChanges) { v -> set { it.copy(notifyChanges = v) } }
            Toggle("Watchlist", "When the daily update changes the score of an app you're watching.", s.notifyWatch) { v -> set { it.copy(notifyWatch = v) } }
        }

        Section("App lock", Icons.Rounded.Lock) {
            val act = ctx as? com.jonjackson.xray.MainActivity
            Toggle("Lock X-Ray", "Ask for your fingerprint, face or screen lock when it opens. Also hides it in recent apps and blocks screenshots.", s.appLock) { v ->
                when {
                    act == null -> {}
                    v && !act.canLock() -> Toast.makeText(ctx, "Set a screen lock on your phone first (Settings → Security).", Toast.LENGTH_LONG).show()
                    else -> act.authenticate(if (v) "Turn on app lock" else "Turn off app lock") { ok -> if (ok) { app.unlocked = true; set { it.copy(appLock = v) } } }
                }
            }
            if (s.appLock) {
                Spacer(Modifier.height(8.dp))
                Label("Lock again after")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Straight away", 60 to "1 minute", 300 to "5 minutes", 1800 to "30 minutes").forEach { (sec, l) -> Choice(l, s.lockAfter == sec) { set { it.copy(lockAfter = sec) } } }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("Uses your phone's own lock. X-Ray never sees or stores it.", style = MaterialTheme.typography.bodySmall, color = pal.muted)
        }

        Section("Hints & tips", Icons.Rounded.Lightbulb) {
            Toggle("Show hints and tips", "Helpful cards that explain each screen. Warnings are always shown.", s.showHints) { v -> set { it.copy(showHints = v) } }
            ActionRow("Show dismissed tips again", "${s.dismissedHints.size} tip${if (s.dismissedHints.size == 1) "" else "s"} dismissed") {
                scope.launch { app.settings.resetHints() }
            }
        }

        Section("Storage", Icons.Rounded.CleaningServices) {
            ActionRow("Clear checked files", "APK files you've checked: ${formatSize(workspace)}. Your original files aren't touched.") { confirmClear = true }
        }

        Section("Help, updates and more apps", Icons.Rounded.Apps) {
            ActionRow("More apps", "Jonathan Jackson's other free apps, with no adverts.") { Links.open(ctx, Links.SITE) }
            ActionRow("Check for a newer version", "Opens X-Ray's page on torusapps.com.") { Links.open(ctx, Links.PAGE) }
            ActionRow("Website", "torusapps.com/xray") { Links.open(ctx, Links.PAGE) }
            ActionRow("Privacy policy", "torusapps.com/privacy") { Links.open(ctx, Links.PRIVACY) }
            ActionRow("Email", Links.EMAIL) { Links.email(ctx) }
            ActionRow("Open source (GPL-3.0)", "View source and licence") { Links.open(ctx, Links.SOURCE) }
        }

        Section("About", Icons.Rounded.Info) {
            Text("X-Ray ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text("X-Ray checks apps for advertising kits, trackers, risky permissions and security weaknesses, on your phone, before or after you install them.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Label("Open-source software used")
            listOf(
                "Jetpack Compose & AndroidX" to "Apache 2.0",
                "Kotlin & kotlinx.coroutines" to "Apache 2.0",
                "apksig (Android Open Source Project)" to "Apache 2.0",
            ).forEach { (n, l) ->
                Row(Modifier.padding(vertical = 3.dp)) { Text(n, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f)); Pill(l, pal.muted) }
            }
            Spacer(Modifier.height(10.dp))
            Label("Where the daily pack's data comes from")
            Text("Tracker data from Exodus Privacy (exodus-privacy.eu.org), used under the Open Database License (ODbL) 1.0. App details from Google Play and F-Droid. Popular apps are also scanned by X-Ray's own checker.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("exodus-privacy.eu.org", style = MaterialTheme.typography.bodySmall, color = pal.accent, modifier = Modifier.padding(top = 4.dp).clickable { Links.open(ctx, Links.EXODUS) })
            Spacer(Modifier.height(10.dp))
            Text("Company names and logos belong to their owners and are shown only to identify the kits found. Torus Apps isn't connected with them.", style = MaterialTheme.typography.bodySmall, color = pal.muted)
            Spacer(Modifier.height(10.dp))
            Text("Developed by Jonathan Jackson", style = MaterialTheme.typography.bodySmall, color = pal.muted)
            Text(Links.CREDIT, style = MaterialTheme.typography.bodySmall, color = pal.muted)
            Text(Links.EMAIL, style = MaterialTheme.typography.bodySmall, color = pal.accent, modifier = Modifier.clickable { Links.email(ctx) })
        }
        Spacer(Modifier.height(20.dp))
    }

    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("Clear checked files?") },
        text = { Text("Removes X-Ray's copies of the APK files you've checked (${formatSize(workspace)}). Files elsewhere on your phone aren't affected.") },
        confirmButton = { TextButton(onClick = { scope.launch { app.files.clearAll(); workspace = 0; vm.refreshRecent() }; confirmClear = false }) { Text("Clear") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
    )
}

@Composable
private fun Section(title: String, icon: ImageVector, content: @Composable () -> Unit) {
    val pal = LocalPalette.current
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp).background(pal.accent.copy(alpha = 0.12f), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = pal.accent, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun Label(t: String) = Text(t.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    val pal = LocalPalette.current
    val bg by animateColorAsState(if (selected) pal.accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh, label = "bg")
    val fg by animateColorAsState(if (selected) pal.accent else MaterialTheme.colorScheme.onSurface, label = "fg")
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(bg)
            .border(1.dp, if (selected) pal.accent.copy(alpha = 0.5f) else Color.Transparent, RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) { Icon(Icons.Rounded.Check, null, tint = fg, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(5.dp)) }
        Text(label, color = fg, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun Toggle(title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
    val pal = LocalPalette.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onChange(!value) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = pal.accent, checkedThumbColor = Color.White))
    }
}

@Composable
private fun ActionRow(title: String, sub: String, onClick: () -> Unit) {
    val pal = LocalPalette.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = pal.accent)
        Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
