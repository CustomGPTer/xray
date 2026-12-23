// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.lock

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.jonjackson.xray.MainActivity
import com.jonjackson.xray.ui.components.ActionButton

import com.jonjackson.xray.ui.theme.LocalPalette

/** Covers everything until the phone's own lock confirms it's you. */
@Composable
fun LockScreen(activity: MainActivity) {
    val pal = LocalPalette.current
    val pulse by rememberInfiniteTransition(label = "lock").animateFloat(0.92f, 1.06f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "p")
    fun ask() = activity.authenticate { ok -> if (ok) activity.unlock() }
    LaunchedEffect(Unit) { ask() }
    Box(
        // Opaque: nothing behind the lock shows through.
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).background(Brush.verticalGradient(listOf(pal.accent.copy(alpha = 0.18f), MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background)))
            .clickable(remember { MutableInteractionSource() }, null) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Box(Modifier.size(112.dp).graphicsLayer { scaleX = pulse; scaleY = pulse }.background(pal.accent.copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) {
                Box(Modifier.size(78.dp).background(Brush.linearGradient(listOf(pal.accent, pal.accent2)), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(38.dp))
                }
            }
            Spacer(Modifier.height(24.dp))
            Text("X-Ray is locked", style = MaterialTheme.typography.headlineSmall)
            Text("Confirm it's you to carry on.", style = MaterialTheme.typography.bodyMedium, color = pal.muted, modifier = Modifier.padding(top = 6.dp, bottom = 24.dp))
            ActionButton("Unlock", Icons.Rounded.Fingerprint) { ask() }
        }
    }
}
