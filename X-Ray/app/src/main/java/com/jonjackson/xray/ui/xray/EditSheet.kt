// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.xray

import androidx.compose.foundation.verticalScroll
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jonjackson.xray.core.links.ApkEditorHandoff
import com.jonjackson.xray.core.links.Links
import com.jonjackson.xray.ui.components.AppIcon
import com.jonjackson.xray.ui.components.Hints
import com.jonjackson.xray.ui.theme.LocalPalette
import kotlinx.coroutines.launch

/** What Edit does, the catches, then one button: open the app in APK Editor, or get APK Editor if it isn't installed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditSheet(target: XrayTarget, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPalette.current
    val scope = rememberCoroutineScope()
    val installed = remember { ApkEditorHandoff.isInstalled(ctx) }
    var sending by remember { mutableStateOf(false) }
    val h = when (target) {
        is XrayTarget.Installed -> Handoff(target.entry.label, target.entry.versionName, target.entry.apkPaths, target.entry.packageName, null)
        is XrayTarget.Archive -> Handoff(target.file.label ?: target.file.displayName.substringBeforeLast('.'), "", listOf(target.file.basePath) + target.file.splitPaths, target.file.packageName ?: target.key, target.file.basePath)
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true), containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 22.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(h.pkg, h.archive, size = 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(Hints.edit.title, style = MaterialTheme.typography.titleLarge)
                    Text(h.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(Hints.edit.body, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            Hints.edit.bullets.forEach {
                Row(Modifier.padding(top = 8.dp)) {
                    Icon(Icons.Rounded.Warning, null, tint = pal.medium, modifier = Modifier.padding(top = 1.dp).size(16.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(20.dp))
            if (installed) {
                Primary(Icons.Rounded.Edit, if (sending) "Opening APK Editor…" else "Open in APK Editor", busy = sending) {
                    if (sending) return@Primary
                    sending = true
                    scope.launch {
                        runCatching { ApkEditorHandoff.send(ctx, h.label, h.version, h.paths) }
                            .onSuccess { onDismiss() }
                            .onFailure { Toast.makeText(ctx, "Couldn't open APK Editor: ${it.message}", Toast.LENGTH_LONG).show() }
                        sending = false
                    }
                }
            } else {
                Text("APK Editor isn't on this phone yet. It's free, with no adverts and no account.", style = MaterialTheme.typography.bodySmall, color = pal.muted)
                Spacer(Modifier.height(10.dp))
                Primary(Icons.AutoMirrored.Rounded.OpenInNew, "Get APK Editor") { Links.open(ctx, Links.APK_EDITOR_PAGE); onDismiss() }
            }
        }
    }
}

@Composable
private fun Primary(icon: ImageVector, text: String, busy: Boolean = false, onClick: () -> Unit) {
    val pal = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(18.dp))
            .background(Brush.horizontalGradient(listOf(pal.accent, pal.accent2)))
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Color(0xFF04201B), strokeWidth = 2.5.dp)
        else Icon(icon, null, tint = Color(0xFF04201B), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, color = Color(0xFF04201B), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
    }
}

private data class Handoff(val label: String, val version: String, val paths: List<String>, val pkg: String, val archive: String?)
