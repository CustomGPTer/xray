// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jonjackson.xray.core.scan.SdkBrands
import com.jonjackson.xray.core.scan.SdkSignature
import com.jonjackson.xray.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The company's real logo, from the signed daily pack. Until the pack has one, a tile in the
 * company's brand colour with its initials stands in, so the list never looks empty.
 */
@Composable
fun SdkLogo(sdk: SdkSignature, size: Dp = 34.dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val brand = SdkBrands.of(sdk)
    val logo by produceState<ImageBitmap?>(null, sdk.id) {
        value = withContext(Dispatchers.IO) {
            val f = File(ctx.filesDir, "pack/logos/${sdk.id}.png")
            if (f.exists()) runCatching { BitmapFactory.decodeFile(f.path)?.asImageBitmap() }.getOrNull() else null
        }
    }
    val pal = LocalPalette.current
    val shape = RoundedCornerShape(size * 0.3f)
    val c = Color(brand.colour)
    if (logo != null) {
        Box(
            modifier.size(size).clip(shape).background(Color.White).border(1.dp, pal.cardBorder, shape).padding(size * 0.12f),
            contentAlignment = Alignment.Center,
        ) { Image(logo!!, brand.company, Modifier.size(size * 0.76f)) }
    } else {
        Box(
            modifier.size(size).clip(shape).background(Brush.linearGradient(listOf(c, c.copy(red = c.red * 0.78f, green = c.green * 0.78f, blue = c.blue * 0.78f))))
                .border(1.dp, Color.White.copy(alpha = 0.14f), shape),
            contentAlignment = Alignment.Center,
        ) {
            val light = (0.299f * c.red + 0.587f * c.green + 0.114f * c.blue) > 0.72f
            Text(brand.initials, color = if (light) Color(0xFF111111) else Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * (if (brand.initials.length == 1) 0.46f else 0.36f)).sp)
        }
    }
}
