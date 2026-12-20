// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.perm

import android.content.pm.PackageManager

/** Android side of the permission table: falls back to the system's own label for unknown permissions. */
object PermissionCatalog {
    val known get() = PermissionTable.known

    fun describe(name: String, pm: PackageManager?): PermDescription {
        PermissionTable.lookup(name)?.let { return it }
        if (name.endsWith(".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")) return PermDescription(
            "Internal app permission", "Added automatically by Android's libraries so the app's own internal messages stay private. Harmless.",
            Risk.NONE, PermGroup.OTHER, false,
        )
        val info = runCatching { pm?.getPermissionInfo(name, 0) }.getOrNull()
        val label = info?.loadLabel(pm!!)?.toString()?.takeIf { it.isNotBlank() && it != name }
        val desc = info?.loadDescription(pm!!)?.toString()?.takeIf { it.isNotBlank() }
        // Same rule as TorusApps.com: other Android permissions are low risk, permissions an app defines for itself are harmless.
        val risk = if (name.startsWith("android.permission.") || name.startsWith("com.android.")) Risk.LOW else Risk.NONE
        val short = name.substringAfterLast('.').replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
        return PermDescription(
            title = label?.replaceFirstChar { it.uppercase() } ?: short,
            plain = desc ?: if (info == null) "Custom permission defined by an app. Usually used for apps from the same developer to talk to each other." else "No description provided by the system.",
            risk = risk, group = PermGroup.OTHER, mayCrash = risk == Risk.HIGH,
        )
    }
}
