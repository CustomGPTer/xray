// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.jonjackson.xray.data.ThemeMode
import com.jonjackson.xray.ui.theme.LocalPalette
import kotlinx.coroutines.launch

/**
 * Top-left of the home screen: a moon while dark mode is on, a sun while light mode is on.
 * Tapping swaps to the other mode, and the choice is saved so it's the same next time.
 */
@Composable
fun ThemeToggle(modifier: Modifier = Modifier) {
    val app = LocalApp.current
    val pal = LocalPalette.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val dark = pal.isDark
    val sun = Color(0xFFFFC24B)
    val moon = Color(0xFFB9C4FF)
    val tint = if (dark) moon else sun
    IconButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            scope.launch { app.settings.update { it.copy(theme = if (dark) ThemeMode.LIGHT else ThemeMode.DARK) } }
        },
        modifier = modifier.size(46.dp).clip(CircleShape)
            .background(Brush.radialGradient(listOf(tint.copy(alpha = 0.22f), MaterialTheme.colorScheme.surfaceContainerHigh)))
            .border(1.dp, tint.copy(alpha = 0.35f), CircleShape),
    ) {
        AnimatedContent(
            targetState = dark,
            transitionSpec = {
                (fadeIn(tween(260)) + scaleIn(tween(380, easing = FastOutSlowInEasing), initialScale = 0.4f)) togetherWith
                    (fadeOut(tween(180)) + scaleOut(tween(220), targetScale = 0.4f))
            },
            label = "sunmoon",
        ) { isDark ->
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    if (isDark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                    if (isDark) "Dark mode is on. Tap for light mode" else "Light mode is on. Tap for dark mode",
                    tint = if (isDark) moon else sun,
                    modifier = Modifier.size(23.dp).graphicsLayer { rotationZ = if (isDark) -12f else 0f },
                )
            }
        }
    }
}
