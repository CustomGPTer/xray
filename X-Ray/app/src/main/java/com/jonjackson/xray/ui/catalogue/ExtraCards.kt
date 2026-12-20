// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.catalogue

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Recommend
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.foundation.Image
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jonjackson.xray.core.pack.DataSafety
import com.jonjackson.xray.core.pack.NameRow
import com.jonjackson.xray.ui.components.Hint
import com.jonjackson.xray.ui.components.LocalApp
import com.jonjackson.xray.ui.components.Pill
import com.jonjackson.xray.ui.components.ScoreRing
import com.jonjackson.xray.ui.components.SectionTitle
import com.jonjackson.xray.ui.theme.LocalPalette
import com.jonjackson.xray.ui.xray.Card

private val dsHint = Hint("help_datasafety", "What the developer says",
    "Google Play asks every developer to fill in a \"Data safety\" form about what their app collects and shares. X-Ray shows their answers next to what it actually found in the app's code.",
    listOf("Advertising and tracking kits normally send data to the companies that make them.", "The answers are the developer's own. Google doesn't check them before they go live."))

/** The developer's Play "Data safety" answers, set against the kits found. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DataSafetyCard(ds: DataSafety, kitsFound: Int, kitsKnown: Boolean) {
    val pal = LocalPalette.current
    Card {
        SectionTitle("What the developer says", dsHint, Icons.Rounded.FactCheck)
        Spacer(Modifier.height(10.dp))
        val claimsNoSharing = ds.shared.isEmpty()
        if (kitsKnown && claimsNoSharing && kitsFound > 0) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pal.high.copy(alpha = 0.10f))
                    .border(1.dp, pal.high.copy(alpha = 0.35f), RoundedCornerShape(16.dp)).padding(12.dp),
            ) {
                Icon(Icons.Rounded.ReportProblem, null, tint = pal.high, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Doesn't add up", style = MaterialTheme.typography.titleSmall, color = pal.high)
                    Text("The developer says no data is shared with other companies, but X-Ray found $kitsFound advertising and tracking kit${if (kitsFound == 1) "" else "s"} in the app. Those kits normally send data to the companies that make them.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        Claim("Shared with other companies", if (claimsNoSharing) listOf("Nothing, they say") else ds.shared, if (claimsNoSharing) pal.ok else pal.medium)
        Spacer(Modifier.height(10.dp))
        Claim("Collected by the app", if (ds.collected.isEmpty()) listOf("Nothing, they say") else ds.collected, pal.low)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Tick(ds.encrypted, "Encrypted in transit")
            Tick(ds.deletable, "You can ask to delete it")
        }
        Spacer(Modifier.height(8.dp))
        Text("From the app's Google Play page.", style = MaterialTheme.typography.labelSmall, color = pal.muted)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Claim(title: String, items: List<String>, c: androidx.compose.ui.graphics.Color) {
    Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(6.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { items.forEach { Pill(it, c) } }
}

@Composable
private fun Tick(on: Boolean, label: String) {
    val pal = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(if (on) Icons.Rounded.CheckCircle else Icons.Rounded.ReportProblem, null, tint = if (on) pal.ok else pal.muted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(if (on) label else "Not: ${label.lowercase()}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Better-scoring apps that do the same job. */
@Composable
fun AlternativesCard(rows: List<NameRow>, onOpen: (String) -> Unit) {
    if (rows.isEmpty()) return
    Card {
        SectionTitle("Safer alternatives", Hint("help_alts", "Safer alternatives", "Popular apps in the same category that score at least 10 points higher, from X-Ray's daily list. Check that one does what you need before switching."), Icons.Rounded.Recommend)
        Spacer(Modifier.height(8.dp))
        rows.forEach { r ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onOpen(r.pkg) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CatIcon(r.pkg, 42.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(r.dev.ifBlank { null }, installs(r.installs), if (r.fdroid) "F-Droid" else null).joinToString("  ·  "), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                ScoreRing(r.score, size = 36.dp)
            }
        }
    }
}

fun installs(n: Long): String? = when {
    n >= 1_000_000_000 -> "${n / 1_000_000_000}B+ installs"
    n >= 1_000_000 -> "${n / 1_000_000}M+ installs"
    n >= 1_000 -> "${n / 1_000}K+ installs"
    n > 0 -> "$n+ installs"
    else -> null
}

/** An app's icon from the daily pack (apps that aren't on the phone). */
@Composable
fun CatIcon(pkg: String, size: Dp, modifier: Modifier = Modifier) {
    val app = LocalApp.current
    val bmp by produceState<ImageBitmap?>(null, pkg) { value = app.catalogue.icon(pkg) }
    val pal = LocalPalette.current
    Box(modifier.size(size).clip(RoundedCornerShape(size * 0.26f)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
        bmp?.let { Image(it, null, Modifier.size(size)) }
            ?: Box(Modifier.size(size * 0.4f).background(Brush.linearGradient(listOf(pal.accent.copy(alpha = 0.3f), pal.accent2.copy(alpha = 0.3f))), CircleShape))
    }
}

@Suppress("unused") private val keep = Icons.Rounded.Verified to FontWeight.Bold
