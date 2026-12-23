// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jonjackson.xray.core.apps.AppEntry
import com.jonjackson.xray.core.score.PrivacyScoring
import com.jonjackson.xray.ui.PhoneSummary
import com.jonjackson.xray.ui.ScanProgress
import com.jonjackson.xray.ui.components.AppIcon
import com.jonjackson.xray.ui.components.HelpButton
import com.jonjackson.xray.ui.components.Hints
import com.jonjackson.xray.ui.components.forScore
import com.jonjackson.xray.ui.theme.LocalPalette

/** The hero card at the top of My phone: one score for the whole phone, and the apps pulling it down. */
@Composable
fun PhoneScoreCard(s: PhoneSummary?, progress: ScanProgress, onOpen: (AppEntry) -> Unit, modifier: Modifier = Modifier) {
    val pal = LocalPalette.current
    val shape = RoundedCornerShape(26.dp)
    val score = s?.score?.takeIf { !progress.running || (s.scored >= 3) }
    val col = if (score == null) pal.accent else pal.forScore(score)
    Column(
        modifier.fillMaxWidth().clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .background(Brush.radialGradient(listOf(col.copy(alpha = 0.16f), Color.Transparent), center = Offset(140f, 120f), radius = 900f))
            .border(1.dp, Brush.linearGradient(listOf(col.copy(alpha = 0.45f), pal.cardBorder, pal.accent2.copy(alpha = 0.3f))), shape)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.PhoneAndroid, null, tint = pal.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Phone privacy score", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            HelpButton(Hints.phoneScore)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BigGauge(score, scanning = progress.running && score == null, size = 128.dp)
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                when {
                    score != null -> {
                        Text(PrivacyScoring.grade(score), style = MaterialTheme.typography.headlineSmall, color = col)
                        Text("Average of the ${s.scored} app${if (s.scored == 1) "" else "s"} you installed", style = MaterialTheme.typography.bodySmall, color = pal.muted)
                    }
                    progress.running || s == null -> {
                        Text("Scanning your apps", style = MaterialTheme.typography.titleLarge)
                        Text("Everything is checked on this phone. Nothing is sent anywhere.", style = MaterialTheme.typography.bodySmall, color = pal.muted)
                    }
                    // Idle with nothing scored: says why, instead of claiming a scan is running.
                    !com.jonjackson.xray.ui.components.LocalSettings.current.scanInBackground -> {
                        Text("Not checked yet", style = MaterialTheme.typography.titleLarge)
                        Text("Background checks are off. Open an app to check it, or use \"Check all apps again\" in Settings.", style = MaterialTheme.typography.bodySmall, color = pal.muted)
                    }
                    else -> {
                        Text("No score yet", style = MaterialTheme.typography.titleLarge)
                        Text(if (s.total == 0) "There are no apps you installed to check." else "None of your apps could be fully checked yet.", style = MaterialTheme.typography.bodySmall, color = pal.muted)
                    }
                }
                if (progress.running) {
                    Spacer(Modifier.height(8.dp))
                    Text("${progress.done} of ${progress.total} checked", style = MaterialTheme.typography.labelMedium, color = pal.accent)
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(pal.accent.copy(alpha = 0.14f))) {
                        Box(Modifier.fillMaxWidth(progress.fraction.coerceIn(0.03f, 1f)).height(4.dp).clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(listOf(pal.accent, pal.accent2))))
                    }
                }
            }
        }
        if (s != null && s.scored > 0) {
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat(Icons.Rounded.Campaign, "${s.withAds}", "with ads", pal.high, Modifier.weight(1f))
                Stat(Icons.Rounded.Radar, "${s.withTrackers}", "with trackers", pal.medium, Modifier.weight(1f))
                Stat(Icons.Rounded.Hub, "${s.adKits + s.trackerKits}", "kits found", pal.accent2, Modifier.weight(1f))
            }
            if (s.worst.isNotEmpty() && (s.score ?: 100) < 100) {
                Spacer(Modifier.height(16.dp))
                Text("Pulling your score down", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    s.worst.take(5).forEach { e ->
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { onOpen(e) }.padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AppIcon(e.packageName, size = 42.dp)
                            Spacer(Modifier.height(4.dp))
                            Text(e.label, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    repeat(5 - s.worst.size.coerceAtMost(5)) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun Stat(icon: ImageVector, value: String, label: String, c: Color, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(c.copy(alpha = 0.09f)).border(1.dp, c.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = c, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c)
        }
        Text(label, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Large score dial: a 270° arc that sweeps up to the score, with a soft glow. While scanning, a beam circles. */
@Composable
fun BigGauge(score: Int?, scanning: Boolean, size: Dp) {
    val pal = LocalPalette.current
    val anim = remember { Animatable(0f) }
    LaunchedEffect(score) { if (score != null) anim.animateTo(score / 100f, tween(1300, easing = FastOutSlowInEasing)) }
    val spin by rememberInfiniteTransition(label = "spin").animateFloat(0f, 360f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "r")
    val col = if (score == null) pal.accent else pal.forScore(score)
    val track = MaterialTheme.colorScheme.outlineVariant
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val sw = 11.dp.toPx()
            val d = this.size.minDimension - sw
            val tl = Offset(sw / 2, sw / 2)
            drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.18f), Color.Transparent)), radius = this.size.minDimension / 2)
            drawArc(track, 135f, 270f, false, tl, Size(d, d), style = Stroke(sw, cap = StrokeCap.Round))
            if (score != null) {
                drawArc(col.copy(alpha = 0.25f), 135f, 270f * anim.value, false, tl, Size(d, d), style = Stroke(sw * 2.1f, cap = StrokeCap.Round))
                drawArc(Brush.sweepGradient(listOf(col.copy(alpha = 0.6f), col, col.copy(alpha = 0.6f))), 135f, 270f * anim.value, false, tl, Size(d, d), style = Stroke(sw, cap = StrokeCap.Round))
            } else if (scanning) {
                rotate(spin) {
                    drawArc(Brush.sweepGradient(listOf(Color.Transparent, pal.accent.copy(alpha = 0.9f), Color.Transparent)), 0f, 90f, false, tl, Size(d, d), style = Stroke(sw, cap = StrokeCap.Round))
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Rounded while moving, and exactly the stored score once it settles.
            Text(if (score == null) "··" else "${if (anim.isRunning) kotlin.math.round(anim.value * 100).toInt() else score}", fontSize = (size.value * 0.27f).sp, fontWeight = FontWeight.Bold, color = col)
            Text("/ 100", fontSize = 11.sp, color = pal.muted)
        }
    }
}
