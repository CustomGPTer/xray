// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.components

import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jonjackson.xray.XrayApp
import com.jonjackson.xray.core.perm.Risk
import com.jonjackson.xray.data.AppSettings
import com.jonjackson.xray.ui.theme.LocalPalette
import com.jonjackson.xray.ui.theme.Palette
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val LocalApp = staticCompositionLocalOf<XrayApp> { error("No app") }
val LocalSettings = compositionLocalOf { AppSettings() }

/** Opens the help sheet for a hint from anywhere in the UI. */
class HelpController { var current by mutableStateOf<Hint?>(null) }
val LocalHelp = staticCompositionLocalOf { HelpController() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpSheetHost(controller: HelpController) {
    val hint = controller.current ?: return
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val pal = LocalPalette.current
    ModalBottomSheet(onDismissRequest = { controller.current = null }, sheetState = state, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 28.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).background(pal.accent.copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.HelpOutline, null, tint = pal.accent, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(hint.title, style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(14.dp))
            Text(hint.body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            hint.bullets.forEach {
                Row(Modifier.padding(top = 10.dp)) {
                    Box(Modifier.padding(top = 8.dp).size(6.dp).background(pal.accent, CircleShape))
                    Spacer(Modifier.width(12.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                "Got it",
                color = pal.accent, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.End).clip(RoundedCornerShape(50))
                    .clickable { scope.launch { state.hide(); controller.current = null } }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
fun HelpButton(hint: Hint, modifier: Modifier = Modifier) {
    val help = LocalHelp.current
    IconButton(onClick = { help.current = hint }, modifier = modifier.size(36.dp)) {
        Icon(Icons.AutoMirrored.Rounded.HelpOutline, "What is this?", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
    }
}

/**
 * A tip card. Ordinary tips can be dismissed and are hidden when hints are switched off in Settings.
 * Warnings ([warning]) always stay, whatever the hints setting, as Settings promises.
 */
@Composable
fun TipCard(hint: Hint, modifier: Modifier = Modifier, warning: Boolean = false) {
    val settings = LocalSettings.current
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val pal = LocalPalette.current
    val visible = warning || (settings.showHints && hint.id !in settings.dismissedHints)
    val tint = if (warning) pal.medium else pal.accent
    AnimatedVisibility(visible, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically(), modifier = modifier) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(Brush.horizontalGradient(listOf(tint.copy(alpha = 0.14f), tint.copy(alpha = 0.04f))))
                .border(1.dp, tint.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
        ) {
            Icon(Icons.Rounded.Lightbulb, null, tint = readableOn(tint, tint.copy(alpha = 0.14f).compositeOver(MaterialTheme.colorScheme.surface), 3f), modifier = Modifier.padding(top = 2.dp).size(18.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(hint.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(2.dp))
                Text(hint.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!warning) IconButton(onClick = { scope.launch { app.settings.dismissHint(hint.id) } }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Close, "Dismiss tip", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            } else Spacer(Modifier.width(10.dp))
        }
    }
}

/** Card with a hairline border and a faint top highlight. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val pal = LocalPalette.current
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (pal.isDark) 0.035f else 0f), Color.Transparent)))
            .border(1.dp, pal.cardBorder, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

@Composable
fun SectionTitle(title: String, hint: Hint? = null, icon: ImageVector? = null, trailing: (@Composable () -> Unit)? = null) {
    val pal = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        if (icon != null) {
            Box(Modifier.size(30.dp).background(pal.accent.copy(alpha = 0.12f), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = pal.accent, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(10.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        trailing?.invoke()
        if (hint != null) HelpButton(hint)
    }
}

/**
 * [fg] darkened (light backgrounds) or lightened (dark backgrounds) just enough to reach [ratio] contrast
 * against [bg]. Small 11 sp labels need 4.5 to 1.
 */
fun readableOn(fg: Color, bg: Color, ratio: Float = 4.5f): Color {
    fun contrast(a: Color, b: Color): Float { val la = a.luminance() + 0.05f; val lb = b.luminance() + 0.05f; return maxOf(la, lb) / minOf(la, lb) }
    if (contrast(fg, bg) >= ratio) return fg
    val toward = if (bg.luminance() > 0.4f) Color.Black else Color.White
    var t = 0f; var c = fg
    while (t < 1f && contrast(c, bg) < ratio) { t += 0.05f; c = androidx.compose.ui.graphics.lerp(fg, toward, t) }
    return c
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier, icon: ImageVector? = null, filled: Boolean = false) {
    // The label colour is checked against the tinted background it actually sits on, in light and dark themes.
    val behind = color.copy(alpha = 0.13f).compositeOver(MaterialTheme.colorScheme.surfaceContainer)
    val ink = if (filled) (if (color.luminance() > 0.35f) Color.Black else Color.White) else readableOn(color, behind)
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(if (filled) color else color.copy(alpha = 0.13f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = ink, modifier = Modifier.size(12.dp)); Spacer(Modifier.width(4.dp)) }
        Text(text, color = ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

fun Palette.forRisk(r: Risk): Color = when (r) { Risk.HIGH -> high; Risk.MEDIUM -> medium; Risk.LOW -> low; Risk.NONE -> ok }

fun Palette.forScore(s: Int): Color = when { s >= 90 -> ok; s >= 70 -> accent; s >= 50 -> medium; else -> high }

/** Small animated ring showing a 0–100 score. */
@Composable
fun ScoreRing(score: Int?, size: Dp = 38.dp, stroke: Dp = 3.5.dp, showText: Boolean = true) {
    val pal = LocalPalette.current
    val anim = remember { Animatable(0f) }
    LaunchedEffect(score) { if (score != null) { anim.animateTo(score / 100f, tween(900, easing = FastOutSlowInEasing)); anim.snapTo(score / 100f) } }
    val color = if (score == null) pal.muted else pal.forScore(score)
    val track = MaterialTheme.colorScheme.outlineVariant
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val sw = stroke.toPx()
            val d = this.size.minDimension - sw
            drawArc(track, 0f, 360f, false, Offset(sw / 2, sw / 2), Size(d, d), style = Stroke(sw))
            if (score != null) drawArc(color, -90f, 360f * anim.value, false, Offset(sw / 2, sw / 2), Size(d, d), style = Stroke(sw, cap = StrokeCap.Round))
        }
        if (showText) Text(score?.toString() ?: "·", fontSize = (size.value * 0.3f).sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
fun AppIcon(packageName: String, archivePath: String? = null, size: Dp = 52.dp, modifier: Modifier = Modifier) {
    val app = LocalApp.current
    val bmp by produceState<ImageBitmap?>(null, packageName, archivePath) { value = app.apps.icon(packageName, archivePath) }
    val pal = LocalPalette.current
    Box(modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
        val a = remember { Animatable(0f) }
        LaunchedEffect(bmp) { if (bmp != null) a.animateTo(1f, tween(220)) }
        bmp?.let { Image(it, null, Modifier.size(size).graphicsLayer { alpha = a.value; scaleX = 0.9f + 0.1f * a.value; scaleY = scaleX }) }
            ?: Box(Modifier.size(size * 0.4f).background(pal.muted.copy(alpha = 0.2f), CircleShape))
    }
}

@Composable
fun Shimmer(modifier: Modifier) {
    val tr = rememberInfiniteTransition(label = "shimmer")
    val x by tr.animateFloat(-1f, 2f, infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart), label = "x")
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(modifier.background(Brush.linearGradient(listOf(base, base.copy(alpha = 0.4f), base), start = Offset(x * 300f, 0f), end = Offset(x * 300f + 300f, 0f))))
}

@Composable
fun KeyValue(key: String, value: String, mono: Boolean = false, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick) else Modifier).padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(key, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(128.dp))
        Text(
            value, style = if (mono) MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace) else MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium, maxLines = if (mono) 5 else 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )
    }
}

fun formatSize(b: Long): String = when {
    b >= 1L shl 30 -> "%.2f GB".format(b / (1024.0 * 1024 * 1024))
    b >= 1L shl 20 -> "%.1f MB".format(b / (1024.0 * 1024))
    b >= 1024 -> "%.0f kB".format(b / 1024.0)
    else -> "$b B"
}

private val dateFmt = SimpleDateFormat("d MMM yyyy", Locale.UK)
private val dateTimeFmt = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.UK)
fun formatDate(t: Long): String = if (t <= 0) "—" else dateFmt.format(Date(t))
fun formatDateTime(t: Long): String = if (t <= 0) "—" else dateTimeFmt.format(Date(t))

/** Gradient call-to-action button. */
@Composable
fun ActionButton(label: String, icon: ImageVector? = null, enabled: Boolean = true, busy: Boolean = false, onClick: () -> Unit) {
    val pal = LocalPalette.current
    val on = enabled && !busy
    Row(
        Modifier.clip(RoundedCornerShape(16.dp))
            .background(if (on) Brush.horizontalGradient(listOf(pal.accent, pal.accent2)) else Brush.horizontalGradient(listOf(pal.muted.copy(alpha = 0.3f), pal.muted.copy(alpha = 0.3f))))
            .clickable(enabled = on, onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) androidx.compose.material3.CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        else if (icon != null) Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
        if (busy || icon != null) Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
    }
}
