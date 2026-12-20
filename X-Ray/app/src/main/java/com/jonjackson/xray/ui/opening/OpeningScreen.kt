// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.opening

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.jonjackson.xray.ui.theme.Ink
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val Teal = Color(0xFF2EE6C5)
private val Violet = Color(0xFF8B7CFF)
private val Red = Color(0xFFFF5D73)
private val Amber = Color(0xFFFFB547)
private val Ice = Color(0xFFE8FFFB)

/** A piece of code inside the phone: where it sits (0–1 of the screen area) and what it turns out to be. */
private data class Node(val x: Float, val y: Float, val colour: Color, val logo: Int = -1)

private val nodes = listOf(
    Node(0.22f, 0.16f, Teal), Node(0.70f, 0.13f, Red, logo = 2), Node(0.44f, 0.24f, Teal, logo = 0),
    Node(0.80f, 0.33f, Amber), Node(0.30f, 0.40f, Teal), Node(0.58f, 0.44f, Teal, logo = 1),
    Node(0.18f, 0.58f, Red), Node(0.66f, 0.62f, Teal), Node(0.42f, 0.70f, Amber),
    Node(0.78f, 0.80f, Teal), Node(0.26f, 0.84f, Teal), Node(0.54f, 0.88f, Red),
)
private val links = listOf(0 to 2, 2 to 1, 2 to 5, 4 to 5, 3 to 5, 4 to 6, 5 to 7, 7 to 8, 8 to 10, 7 to 9, 8 to 11, 6 to 8)

/** Where the three logo nodes end up, matching the launcher icon (fractions of the phone). */
private val logoSpots = listOf(Offset(0.294f, 0.24f), Offset(0.5f, 0.333f), Offset(0.706f, 0.204f))

/** Length of the opening animation. */
const val OPENING_MS = 2000

private val easeOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val easeInOut = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

private fun seg(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)

/**
 * Two-second opening: a phone outline draws itself, an X-ray beam sweeps down it lighting up the code inside
 * (red and amber dots are trackers), then everything snaps into the X-Ray logo with the name beneath.
 * Tap anywhere to skip.
 */
@Composable
fun OpeningScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val reduced = remember { runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }
    val t = remember { Animatable(if (reduced) 1f else 0f) }
    val tm = rememberTextMeasurer()
    LaunchedEffect(Unit) {
        if (reduced) { delay(600); onDone(); return@LaunchedEffect }
        t.animateTo(1f, tween(OPENING_MS, easing = LinearEasing))
        onDone()
    }
    Box(
        Modifier.fillMaxSize().background(Ink.Navy0)
            .clickable(remember { MutableInteractionSource() }, null) { onDone() }
            .semantics { contentDescription = "X-Ray. Tap to skip." },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val p = t.value
            val w = size.width; val h = size.height
            val phoneW = min(w * 0.40f, h * 0.24f)
            val phoneH = phoneW * 1.6f
            val cx = w / 2f
            val cy = h * 0.42f

            // The whole mark settles with a small overshoot when it snaps into the logo.
            val snap = seg(p, 0.58f, 0.76f)
            val bump = if (snap > 0f) 1f + 0.06f * sin(PI.toFloat() * snap) else 1f
            val rise = easeOut.transform(seg(p, 0f, 0.3f))

            background(p)

            withTransform({ scale(bump * (0.92f + 0.08f * rise), bump * (0.92f + 0.08f * rise), Offset(cx, cy)) }) {
                val left = cx - phoneW / 2; val top = cy - phoneH / 2
                val r = phoneW * 0.22f
                val phone = RoundRect(Rect(left, top, left + phoneW, top + phoneH), CornerRadius(r, r))
                val path = Path().apply { addRoundRect(phone) }

                // beam position: sweeps the phone from top to bottom, then rests at the logo's beam line
                val sweep = easeInOut.transform(seg(p, 0.16f, 0.58f))
                val restY = top + phoneH * 0.52f
                val sweepY = top - phoneH * 0.06f + (phoneH * 1.12f) * sweep
                val beamY = if (snap > 0f) sweepY + (restY - sweepY) * easeOut.transform(snap) else sweepY
                val swept = max(top, min(sweepY, top + phoneH))
                val revealTo = if (snap > 0f) swept + (restY - swept) * easeOut.transform(snap) else swept

                // lit glass behind the beam
                clipPath(path) {
                    drawRect(
                        Brush.verticalGradient(listOf(Teal.copy(alpha = 0.02f), Teal.copy(alpha = 0.20f)), startY = top, endY = revealTo + 1f),
                        topLeft = Offset(left, top), size = Size(phoneW, max(0f, revealTo - top)),
                    )
                    val logoFade = 1f - seg(p, 0.6f, 0.72f)
                    // code nodes and their links, lit as the beam passes
                    fun pos(n: Node, i: Int): Offset {
                        val base = Offset(left + n.x * phoneW, top + n.y * phoneH)
                        if (n.logo < 0 || snap == 0f) return base
                        val s = logoSpots[n.logo]
                        val target = Offset(left + s.x * phoneW, top + s.y * phoneH)
                        val k = easeOut.transform(snap)
                        return base + (target - base) * k
                    }
                    fun lit(n: Node) = seg(sweepY, top + n.y * phoneH - phoneH * 0.02f, top + n.y * phoneH + phoneH * 0.08f)
                    links.forEach { (a, b) ->
                        val na = nodes[a]; val nb = nodes[b]
                        val l = min(lit(na), lit(nb))
                        val keep = if (na.logo >= 0 && nb.logo >= 0) 1f else logoFade
                        if (l > 0f && keep > 0f) drawLine(Teal.copy(alpha = 0.55f * l * keep), pos(na, a), pos(nb, b), strokeWidth = phoneW * 0.018f, cap = StrokeCap.Round)
                    }
                    if (snap > 0f) { // logo's own stem down to the beam
                        val stemTop = pos(nodes[5], 5)
                        drawLine(Teal.copy(alpha = 0.7f * snap), stemTop, Offset(stemTop.x, top + phoneH * 0.47f), strokeWidth = phoneW * 0.03f, cap = StrokeCap.Round)
                    }
                    nodes.forEachIndexed { i, n ->
                        val l = lit(n)
                        val keep = if (n.logo >= 0) 1f else logoFade
                        if (l <= 0f || keep <= 0f) return@forEachIndexed
                        val c = if (n.logo >= 0 && snap > 0f) lerp(n.colour, if (n.logo == 2) Red else Ice, snap) else n.colour
                        val rad = phoneW * (if (n.logo == 2) 0.06f else 0.045f)
                        val o = pos(n, i)
                        drawCircle(c.copy(alpha = 0.25f * l * keep), rad * 2.6f, o)
                        drawCircle(c.copy(alpha = l * keep), rad * (0.6f + 0.4f * l), o)
                        if (n.colour != Teal && l >= 1f && n.logo < 0) { // tracker found: a ring pulses out
                            val ring = seg(p, 0.2f + n.y * 0.4f, 0.32f + n.y * 0.4f)
                            if (ring in 0.01f..0.99f) drawCircle(n.colour.copy(alpha = (1 - ring) * 0.8f * keep), rad * (1.5f + 3f * ring), o, style = Stroke(phoneW * 0.012f))
                        }
                    }
                }

                // outline draws itself
                val draw = easeOut.transform(seg(p, 0.0f, 0.34f))
                val pm = PathMeasure().apply { setPath(path, false) }
                val part = Path(); pm.getSegment(0f, pm.length * draw, part, true)
                drawPath(part, Brush.linearGradient(listOf(Teal, Violet), Offset(left, top), Offset(left + phoneW, top + phoneH)), style = Stroke(phoneW * (0.075f + 0.02f * snap), cap = StrokeCap.Round))
                // speaker slot
                val sp = seg(p, 0.25f, 0.4f)
                if (sp > 0f) drawLine(Teal.copy(alpha = 0.7f * sp), Offset(cx - phoneW * 0.11f, top + phoneH * 0.09f), Offset(cx + phoneW * 0.11f, top + phoneH * 0.09f), strokeWidth = phoneW * 0.04f, cap = StrokeCap.Round)

                // the beam
                val beamOn = seg(p, 0.12f, 0.2f)
                if (beamOn > 0f) {
                    val half = phoneW * (0.78f + 0.12f * snap)
                    drawLine(
                        Brush.horizontalGradient(listOf(Color.Transparent, Teal.copy(alpha = 0.32f * beamOn), Color.Transparent), cx - half, cx + half),
                        Offset(cx - half, beamY), Offset(cx + half, beamY), strokeWidth = phoneW * 0.2f, cap = StrokeCap.Round,
                    )
                    drawLine(
                        Brush.horizontalGradient(listOf(Color.Transparent, Ice.copy(alpha = beamOn), Color.Transparent), cx - half, cx + half),
                        Offset(cx - half, beamY), Offset(cx + half, beamY), strokeWidth = phoneW * 0.055f, cap = StrokeCap.Round,
                    )
                }
            }

            // name and promise
            val txt = easeOut.transform(seg(p, 0.66f, 0.9f))
            if (txt > 0f) {
                val title = tm.measure("X-Ray", TextStyle(color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (8 - 6 * txt).sp))
                val y = cy + phoneW * 0.8f * 1.06f + phoneW * 0.35f + (1 - txt) * 30f
                drawText(title, topLeft = Offset(cx - title.size.width / 2f, y), alpha = txt)
                val tag = tm.measure("See inside every app", TextStyle(color = Color(0xFF9AA4BD), fontSize = 15.sp, letterSpacing = 1.2.sp))
                val t2 = easeOut.transform(seg(p, 0.74f, 0.96f))
                drawText(tag, topLeft = Offset(cx - tag.size.width / 2f, y + title.size.height + 6f + (1 - t2) * 18f), alpha = t2)
                val u = seg(p, 0.8f, 1f)
                if (u > 0f) {
                    val half = 60f * easeOut.transform(u)
                    val ly = y + title.size.height + tag.size.height + 34f
                    drawLine(Brush.horizontalGradient(listOf(Color.Transparent, Teal, Violet, Color.Transparent), cx - half, cx + half), Offset(cx - half, ly), Offset(cx + half, ly), strokeWidth = 3f, cap = StrokeCap.Round)
                }
            }
        }
    }
}

private fun DrawScope.background(p: Float) {
    val w = size.width; val h = size.height
    val glow = seg(p, 0f, 0.4f)
    drawRect(Brush.radialGradient(listOf(Teal.copy(alpha = 0.12f * glow), Color.Transparent), center = Offset(w * 0.5f, h * 0.38f), radius = w * 0.9f))
    drawRect(Brush.radialGradient(listOf(Violet.copy(alpha = 0.10f * glow), Color.Transparent), center = Offset(w * 0.9f, h * 0.8f), radius = w * 0.8f))
    val step = w / 12f
    val ga = 0.05f * seg(p, 0f, 0.3f)
    var x = step / 2; while (x < w) { drawLine(Color.White.copy(alpha = ga), Offset(x, 0f), Offset(x, h)); x += step }
    var y = step / 2; while (y < h) { drawLine(Color.White.copy(alpha = ga), Offset(0f, y), Offset(w, y)); y += step }
    drawRect(Brush.verticalGradient(listOf(Ink.Navy0.copy(alpha = 0.8f), Color.Transparent, Color.Transparent, Ink.Navy0)))
}

private fun lerp(a: Color, b: Color, f: Float) = Color(a.red + (b.red - a.red) * f, a.green + (b.green - a.green) * f, a.blue + (b.blue - a.blue) * f, a.alpha + (b.alpha - a.alpha) * f)

private operator fun Offset.times(k: Float) = Offset(x * k, y * k)
