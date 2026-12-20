// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.links

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** Every web address X-Ray opens. They open in the phone's browser; X-Ray itself never loads web pages. */
object Links {
    const val SITE = "https://torusapps.com/"
    const val PAGE = "https://torusapps.com/xray/"
    const val PRIVACY = "https://torusapps.com/privacy/"
    const val APK_EDITOR_PAGE = "https://torusapps.com/apkeditor/"
    const val EMAIL = "hello@torusapps.com"
    const val EXODUS = "https://exodus-privacy.eu.org/"
    const val SOURCE = "https://github.com/CustomGPTer/xray"
    const val CREDIT = "X-Ray by Jonathan Jackson – torusapps.com. Free software under GPL-3.0."

    fun open(ctx: Context, url: String) {
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(ctx, "No browser found to open $url", Toast.LENGTH_LONG).show()
        }
    }

    fun email(ctx: Context) {
        runCatching { ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$EMAIL")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { Toast.makeText(ctx, EMAIL, Toast.LENGTH_LONG).show() }
    }
}
