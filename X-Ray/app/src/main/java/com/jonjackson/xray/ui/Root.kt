// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui

import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.statusBarsPadding
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jonjackson.xray.MainActivity
import com.jonjackson.xray.XrayApp
import com.jonjackson.xray.data.AppSettings
import com.jonjackson.xray.data.ThemeMode
import com.jonjackson.xray.ui.apps.AppsScreen
import com.jonjackson.xray.ui.components.HelpController
import com.jonjackson.xray.ui.components.HelpSheetHost
import com.jonjackson.xray.ui.components.LocalApp
import com.jonjackson.xray.ui.components.LocalHelp
import com.jonjackson.xray.ui.components.LocalNavAnimScope
import com.jonjackson.xray.ui.components.LocalSettings
import com.jonjackson.xray.ui.components.LocalSharedScope
import com.jonjackson.xray.ui.search.SearchScreen
import com.jonjackson.xray.ui.catalogue.CatalogueScreen
import com.jonjackson.xray.ui.compare.CompareScreen
import com.jonjackson.xray.ui.compare.ComparePicker
import com.jonjackson.xray.core.links.LinkTarget
import com.jonjackson.xray.core.links.StoreLinks
import com.jonjackson.xray.ui.opening.OpeningScreen
import com.jonjackson.xray.ui.settings.SettingsScreen
import com.jonjackson.xray.ui.theme.Ink
import com.jonjackson.xray.ui.theme.LocalPalette
import com.jonjackson.xray.ui.theme.XrayTheme
import com.jonjackson.xray.ui.watchlist.WatchlistScreen
import com.jonjackson.xray.ui.xray.EditSheet
import com.jonjackson.xray.ui.xray.XrayScreen
import com.jonjackson.xray.ui.xray.XrayTarget
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Docked bottom bar tabs. */
enum class Tab(val label: String, val icon: ImageVector) {
    PHONE("My phone", Icons.Rounded.PhoneAndroid), SEARCH("Search", Icons.Rounded.Search),
    WATCHLIST("Watchlist", Icons.Rounded.Bookmarks), SETTINGS("Settings", Icons.Rounded.Settings)
}

@Composable
fun Root(activity: MainActivity) {
    val app = activity.application as XrayApp
    // Wait for saved settings so the right theme and opening choice are used from the first frame.
    val loaded by remember { app.settings.flow.map<AppSettings, AppSettings?> { it } }.collectAsStateWithLifecycle(null)
    val settings = loaded
    if (settings == null) { Box(Modifier.fillMaxSize().background(Ink.Navy0)); return }

    val systemDark = isSystemInDarkTheme()
    val dark = when (settings.theme) { ThemeMode.LIGHT -> false; ThemeMode.SYSTEM -> systemDark; else -> true }
    LaunchedEffect(dark) { activity.applyBars(dark) }
    val help = remember { HelpController() }
    val locked by activity.locked

    XrayTheme(settings.theme, settings.accent, settings.materialYou, systemDark) {
        CompositionLocalProvider(LocalApp provides app, LocalSettings provides settings, LocalHelp provides help) {
            androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                var opening by rememberSaveable { mutableStateOf(settings.openingAnimation && !app.openingPlayed) }
                AnimatedContent(
                    targetState = opening,
                    transitionSpec = { (fadeIn(tween(450)) + scaleIn(tween(550, easing = FastOutSlowInEasing), initialScale = 0.96f)) togetherWith (fadeOut(tween(380)) + scaleOut(tween(420), targetScale = 1.06f)) },
                    label = "opening",
                ) { showOpening ->
                    if (showOpening) OpeningScreen { app.openingPlayed = true; opening = false }
                    else {
                        LaunchedEffect(Unit) { app.openingPlayed = true }
                        // While locked the app itself (and any sheet or dialog it has open, which draw in their own
                        // windows above everything) is taken off screen; its place in the app is kept for unlocking.
                        val holder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
                        if (!locked) holder.SaveableStateProvider("shell") { Shell(activity) }
                    }
                }
                if (!locked) HelpSheetHost(help)
                LaunchedEffect(settings.appLock, settings.lockAfter) { activity.applyLock(settings.appLock, settings.lockAfter) }
                if (locked) com.jonjackson.xray.ui.lock.LockScreen(activity)
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Shell(activity: MainActivity) {
    val scope = rememberCoroutineScope()
    val vm: MainViewModel = viewModel()
    val app = LocalApp.current
    val ctx = activity
    var tab by rememberSaveable { mutableStateOf(Tab.PHONE) }
    // Screens opened on top of the tabs, newest last.
    var stackRaw by rememberSaveable { mutableStateOf("") }
    val stack = stackRaw.split('\u0001').filter { it.isNotEmpty() }
    fun push(k: String) { stackRaw = (stack.filter { it != k } + k).joinToString("\u0001") }
    fun pop() {
        // Apps fetched only to be checked are deleted as soon as their X-ray is closed.
        stack.lastOrNull()?.takeIf { it.startsWith("file:f") }?.let { k -> scope.launch { app.files.forget(k.removePrefix("file:")) } }
        stackRaw = stack.dropLast(1).joinToString("\u0001")
    }
    var xrayObj by remember { mutableStateOf<XrayTarget?>(null) }
    val allApps by vm.apps.collectAsStateWithLifecycle()
    val recentFiles by vm.recent.collectAsStateWithLifecycle()
    fun resolveXray(k: String): XrayTarget? = xrayObj?.takeIf { it.key == k } ?: when {
        k.startsWith("file:") -> (recentFiles.firstOrNull { it.id == k.removePrefix("file:") } ?: app.files.fetchedItem(k.removePrefix("file:")))?.let { XrayTarget.Archive(it) }
        else -> allApps?.firstOrNull { it.packageName == k }?.let { XrayTarget.Installed(it) }
    }
    fun openXray(t: XrayTarget) { xrayObj = t; push(t.key) }
    var importing by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<XrayTarget?>(null) }
    var comparing by remember { mutableStateOf<String?>(null) }
    var searchSeed by rememberSaveable { mutableStateOf("") }
    val appsList = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    val pal = LocalPalette.current

    val importUri: (android.net.Uri) -> Unit = { uri ->
        importing = true
        scope.launch {
            runCatching { app.files.import(uri) }
                .onSuccess { f -> vm.refreshRecent(); tab = Tab.SEARCH; openXray(XrayTarget.Archive(f)) }
                .onFailure { Toast.makeText(ctx, it.message ?: "Couldn't open that file.", Toast.LENGTH_LONG).show() }
            importing = false
        }
    }

    // Back on screen: pick up installs, removals and updates made while X-Ray was away.
    val resumed by activity.resumed
    LaunchedEffect(resumed) { if (resumed > 1) vm.refreshOnResume() }

    val incoming by activity.incoming
    LaunchedEffect(incoming) { incoming?.let { activity.incoming.value = null; importUri(it) } }
    val incomingText by activity.incomingText
    LaunchedEffect(incomingText) {
        incomingText?.let { t ->
            activity.incomingText.value = null
            when (val l = StoreLinks.read(t)) {
                is LinkTarget.Package -> push("cat:" + l.pkg)
                is LinkTarget.Name -> { searchSeed = l.words; stackRaw = ""; tab = Tab.SEARCH }
                null -> Toast.makeText(ctx, "That isn't a link to an app", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val openApp by activity.openApp
    LaunchedEffect(openApp, allApps) {
        val p = openApp ?: return@LaunchedEffect
        val apps = allApps ?: return@LaunchedEffect
        activity.openApp.value = null
        // An alert about an app that isn't on the phone (a watched app) opens its catalogue page.
        apps.firstOrNull { it.packageName == p }?.let { openXray(XrayTarget.Installed(it)) } ?: push("cat:$p")
    }
    val openCat: (String) -> Unit = { p -> allApps?.firstOrNull { it.packageName == p }?.let { openXray(XrayTarget.Installed(it)) } ?: push("cat:$p") }

    BackHandler(stack.isNotEmpty()) { pop() }
    BackHandler(stack.isEmpty() && tab != Tab.PHONE) { tab = Tab.PHONE }

    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedScope provides this) {
            AnimatedContent(
                targetState = stack.lastOrNull(),
                transitionSpec = {
                    if (targetState != null) (fadeIn(tween(320)) + slideInHorizontally(tween(380, easing = FastOutSlowInEasing)) { it / 6 }) togetherWith fadeOut(tween(250))
                    else fadeIn(tween(300)) togetherWith (fadeOut(tween(250)) + slideOutHorizontally(tween(320)) { it / 6 })
                },
                label = "overlay",
            ) { top ->
                CompositionLocalProvider(LocalNavAnimScope provides this) {
                    when {
                        top != null && top.startsWith("cat:") -> CatalogueScreen(top.removePrefix("cat:"), vm, onBack = { pop() },
                            onOpenCatalogue = { push("cat:$it") }, onOpenInstalled = { openXray(XrayTarget.Installed(it)) },
                            onOpenFetched = { f -> openXray(XrayTarget.Archive(f)) }, onCompare = { comparing = it })
                        top != null && top.startsWith("cmp:") -> top.removePrefix("cmp:").split('|').let { ab -> CompareScreen(ab[0], ab.getOrElse(1) { ab[0] }, vm, onBack = { pop() }) }
                        top != null -> {
                            val target = resolveXray(top)
                            if (target != null) XrayScreen(target, vm, onBack = { pop() }, onRemoved = { pop(); vm.refreshRecent() }, onEdit = { editing = it }, onOpenCatalogue = { push("cat:$it") }, onCompare = { comparing = it })
                            else MissingTarget(loading = allApps == null, file = top.startsWith("file:"), onBack = { pop() }, onRetry = { vm.load(force = true); vm.refreshRecent() })
                        }
                        else -> Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                            Box(Modifier.weight(1f)) {
                                AnimatedContent(
                                    targetState = tab,
                                    transitionSpec = { fadeIn(tween(220, delayMillis = 60)) togetherWith fadeOut(tween(150)) },
                                    label = "tab",
                                ) { t ->
                                    when (t) {
                                        Tab.PHONE -> AppsScreen(vm, appsList, onEdit = { editing = XrayTarget.Installed(it) }) { openXray(XrayTarget.Installed(it)) }
                                        Tab.SEARCH -> SearchScreen(vm, importing, importUri, onOpenFile = { openXray(XrayTarget.Archive(it)) },
                                            onOpenCatalogue = openCat, onOpenInstalled = { openXray(XrayTarget.Installed(it)) }, initialQuery = searchSeed)
                                        Tab.WATCHLIST -> WatchlistScreen(vm, onOpen = openCat, onCompare = { a, b -> push("cmp:$a|$b") }, onSearch = { tab = Tab.SEARCH })
                                        Tab.SETTINGS -> SettingsScreen(vm)
                                    }
                                }
                            }
                            // Docked bottom bar: full width, attached to the bottom edge.
                            Box(Modifier.fillMaxWidth().height(1.dp).background(pal.cardBorder))
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
                                Tab.entries.forEach { t ->
                                    NavigationBarItem(
                                        selected = tab == t,
                                        onClick = { if (tab != t) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); tab = t },
                                        icon = { Icon(t.icon, null) },
                                        label = { Text(t.label, maxLines = 1) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = pal.accent, selectedTextColor = pal.accent,
                                            indicatorColor = pal.accent.copy(alpha = 0.16f),
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { t -> EditSheet(t, onDismiss = { editing = null }) }
    comparing?.let { first -> ComparePicker(first, vm, onPick = { second -> comparing = null; push("cmp:$first|$second") }, onDismiss = { comparing = null }) }
}

/** Shown when the app or file an X-ray was opened for is no longer there (uninstalled, or removed from Recent). */
@Composable
private fun MissingTarget(loading: Boolean, file: Boolean, onBack: () -> Unit, onRetry: () -> Unit) {
    val pal = LocalPalette.current
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding(), contentAlignment = Alignment.Center) {
        if (loading) { androidx.compose.material3.CircularProgressIndicator(color = pal.accent); return@Box }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Text(if (file) "That file is no longer here" else "That app is no longer on this phone", style = MaterialTheme.typography.titleMedium)
            Text(if (file) "It may have been removed from Recent." else "It may have been uninstalled or disabled.", color = pal.muted,
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp, bottom = 20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                androidx.compose.material3.OutlinedButton(onClick = onBack) { Text("Back") }
                androidx.compose.material3.Button(onClick = onRetry) { Text("Try again") }
            }
        }
    }
}
