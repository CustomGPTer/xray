// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode(val label: String) { DARK("Dark"), LIGHT("Light"), AMOLED("AMOLED black"), SYSTEM("Follow phone") }
enum class Accent(val label: String) { TEAL("Teal"), VIOLET("Violet"), BLUE("Blue"), AMBER("Amber"), ROSE("Rose") }
enum class FetchMode(val label: String) { ASK("Ask first"), AUTO("Automatically"), NEVER("Never") }
enum class UpdateMode(val label: String) { WIFI("Wi-Fi only"), ANY("Any connection"), MANUAL("Only when I ask") }
enum class AppScope(val label: String) { ALL("All"), SYSTEM("System"), USER("User") }
enum class SortBy(val label: String) {
    NAME("Name"), SIZE("Size"), INSTALLED("Install date"), UPDATED("Last update"),
    TARGET_SDK("Target Android"), RISK("Worst score first")
}

data class AppSettings(
    val theme: ThemeMode = ThemeMode.DARK,
    val accent: Accent = Accent.TEAL,
    val materialYou: Boolean = false,
    val openingAnimation: Boolean = true,
    val showHints: Boolean = true,
    val defaultScope: AppScope = AppScope.USER,
    val sortBy: SortBy = SortBy.RISK,
    val sortDescending: Boolean = false,
    val scanInBackground: Boolean = true,
    val dismissedHints: Set<String> = emptySet(),
    /** Optional app lock — off unless the user turns it on. */
    val appLock: Boolean = false,
    /** Seconds in the background before it locks again: 0 = straight away. */
    val lockAfter: Int = 0,
    /** How the daily pack is fetched. */
    val updateMode: UpdateMode = UpdateMode.WIFI,
    /** Offline mode: X-Ray makes no network connections at all. */
    val offline: Boolean = false,
    /** Fetching apps that aren't in the pack, to check them on the phone. */
    val fetchMode: FetchMode = FetchMode.ASK,
    val notifyNew: Boolean = true,
    val notifyChanges: Boolean = true,
    val notifyWatch: Boolean = true,
    /** Apps you're thinking about getting (package names). */
    val watch: Set<String> = emptySet(),
)

private val Context.store by preferencesDataStore("settings")

class SettingsStore(private val ctx: Context) {
    private object K {
        val theme = stringPreferencesKey("theme")
        val accent = stringPreferencesKey("accent")
        val you = booleanPreferencesKey("material_you")
        val opening = booleanPreferencesKey("opening")
        val hints = booleanPreferencesKey("hints")
        val scope = stringPreferencesKey("scope")
        val sort = stringPreferencesKey("sort")
        val desc = booleanPreferencesKey("desc")
        val scan = booleanPreferencesKey("scan")
        val dismissed = stringSetPreferencesKey("dismissed")
        val lock = booleanPreferencesKey("app_lock")
        val lockAfter = androidx.datastore.preferences.core.intPreferencesKey("lock_after")
        val update = stringPreferencesKey("update_mode")
        val offline = booleanPreferencesKey("offline")
        val fetch = stringPreferencesKey("fetch_mode")
        val nNew = booleanPreferencesKey("notify_new")
        val nChg = booleanPreferencesKey("notify_changes")
        val nWatch = booleanPreferencesKey("notify_watch")
        val watch = stringSetPreferencesKey("watch")
    }

    val flow: Flow<AppSettings> = ctx.store.data.map { p -> p.toSettings() }

    private fun Preferences.toSettings() = AppSettings(
        theme = enumOr(this[K.theme], ThemeMode.DARK),
        accent = enumOr(this[K.accent], Accent.TEAL),
        materialYou = this[K.you] ?: false,
        openingAnimation = this[K.opening] ?: true,
        showHints = this[K.hints] ?: true,
        defaultScope = enumOr(this[K.scope], AppScope.USER),
        sortBy = enumOr(this[K.sort], SortBy.RISK),
        sortDescending = this[K.desc] ?: false,
        scanInBackground = this[K.scan] ?: true,
        dismissedHints = this[K.dismissed] ?: emptySet(),
        appLock = this[K.lock] ?: false,
        lockAfter = this[K.lockAfter] ?: 0,
        updateMode = enumOr(this[K.update], UpdateMode.WIFI),
        offline = this[K.offline] ?: false,
        fetchMode = enumOr(this[K.fetch], FetchMode.ASK),
        notifyNew = this[K.nNew] ?: true,
        notifyChanges = this[K.nChg] ?: true,
        notifyWatch = this[K.nWatch] ?: true,
        watch = this[K.watch] ?: emptySet(),
    )

    suspend fun update(block: (AppSettings) -> AppSettings) {
        ctx.store.edit { p ->
            val n = block(p.toSettings())
            p[K.theme] = n.theme.name; p[K.accent] = n.accent.name; p[K.you] = n.materialYou
            p[K.opening] = n.openingAnimation; p[K.hints] = n.showHints; p[K.scope] = n.defaultScope.name
            p[K.sort] = n.sortBy.name; p[K.desc] = n.sortDescending; p[K.scan] = n.scanInBackground
            p[K.dismissed] = n.dismissedHints
            p[K.lock] = n.appLock; p[K.lockAfter] = n.lockAfter
            p[K.update] = n.updateMode.name; p[K.offline] = n.offline
            p[K.fetch] = n.fetchMode.name; p[K.nNew] = n.notifyNew; p[K.nChg] = n.notifyChanges; p[K.nWatch] = n.notifyWatch
            p[K.watch] = n.watch
        }
    }

    suspend fun toggleWatch(pkg: String) = update { it.copy(watch = if (pkg in it.watch) it.watch - pkg else it.watch + pkg) }

    suspend fun dismissHint(id: String) = update { it.copy(dismissedHints = it.dismissedHints + id) }
    suspend fun resetHints() = update { it.copy(dismissedHints = emptySet(), showHints = true) }
}

inline fun <reified E : Enum<E>> enumOr(v: String?, d: E): E =
    v?.let { s -> enumValues<E>().firstOrNull { it.name == s } } ?: d
