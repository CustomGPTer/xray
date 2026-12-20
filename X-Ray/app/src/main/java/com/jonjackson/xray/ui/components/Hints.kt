// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.components

/** Every hint, tip and warning in one place so the wording stays consistent. */
data class Hint(val id: String, val title: String, val body: String, val bullets: List<String> = emptyList())

object Hints {
    val appsWelcome = Hint(
        "tip_apps_welcome", "Tap any app to X-ray it",
        "See its score, the advertising and tracking kits built into it, every permission in plain English, and its security checks. Press and hold an app for quick actions.",
    )
    val phoneScore = Hint(
        "help_phone_score", "Phone privacy score",
        "The average score of the apps you installed yourself. Apps that came with the phone aren't counted, because most can't be removed.",
        listOf(
            "Every app is checked on this phone. Your list of apps is never sent anywhere.",
            "The apps pulling your score down are shown underneath. Tap one to see why.",
            "Each app is checked again only when it updates, or when the daily update brings new kits to look for.",
        ),
    )
    val scanning = Hint(
        "tip_scanning", "Scanning happens on your phone",
        "X-Ray reads each app's code to find advertising and tracking kits. Your list of apps never leaves the phone, and results are saved so each app is only checked again when it updates.",
    )
    val filesWelcome = Hint(
        "tip_files", "Check an app before you install it",
        "Pick an .apk, .apks, .xapk or .apkm file you've downloaded. X-Ray copies it into its own private space, so the file you picked is never changed.",
    )
    val privacyScore = Hint(
        "help_score", "Privacy score",
        "A guide out of 100, worked out the same way as on TorusApps.com. It starts at 100 and loses points for:",
        listOf(
            "Advertising kits built into the app: 10 each",
            "Trackers and analytics kits: 8 each",
            "High-risk permissions (location, microphone, camera, contacts, texts and so on): 6 each",
            "Medium-risk permissions: 3 each",
            "Background parts any other app can start: 2 each, up to 20",
            "Unencrypted traffic 5, debug mode 15, a test-only build or debug signature 10",
            "90 and over is Excellent, 70 and over Good, 50 and over Fair",
        ),
    )
    val permissions = Hint(
        "help_perms", "Permissions",
        "What the app has asked to be allowed to do. \"Allowed\" means you, or the phone, said yes. High-risk ones can reach private data.",
        listOf("You can switch most of these off in the phone's own App info screen. APK Editor can take them out of a copy completely."),
    )
    val ads = Hint(
        "help_ads", "Advertising kits",
        "Code from advertising companies found inside this app. The bar shows how much of each kit is there. A bigger kit usually means more of it is used.",
        listOf("Tap Edit to open the app in APK Editor, where the Ad remover can switch these off in your own copy."),
    )
    val trackers = Hint(
        "help_trackers", "Trackers",
        "Code that reports what you do to analytics, marketing or crash-report companies. Some are simple crash reporters; others build a profile of you.",
    )
    val signing = Hint(
        "help_signing", "Signature",
        "Every Android app is signed by its developer. Android uses this to check that updates really come from the same developer.",
        listOf("If a file you downloaded has a different signature from the app on your phone, Android won't install it as an update. That can be a sign it isn't genuine."),
    )
    val schemes = Hint(
        "help_schemes", "Signature schemes",
        "Android has added stronger signing methods over the years. v1 is the oldest. v2 and v3 protect the whole file. v3.1 supports changing keys. v4 allows faster installs.",
    )
    val components = Hint(
        "help_components", "App parts",
        "Screens, background services, broadcast receivers and data providers. \"Open\" means any other app on your phone can start it without asking.",
    )
    val nativeLibs = Hint(
        "help_native", "Native libraries",
        "Ready-built code for particular phone chips. arm64-v8a is the modern standard.",
    )
    val security = Hint(
        "help_security", "Security checks",
        "Quick checks for common weaknesses. A red or amber mark doesn't mean the app is harmful. It's something to be aware of.",
    )
    val systemApp = Hint(
        "warn_system", "System app",
        "System apps are part of your phone's software and most can't be uninstalled. Their scores don't count towards your phone score.",
    )
    val splitApp = Hint(
        "help_split", "Split app",
        "This app is installed as several APK files: a base, plus pieces for your screen size, language and chip. X-Ray checks every piece.",
    )
    val export = Hint(
        "help_export", "Save APK",
        "Saves a copy of the installed app as a file. Single apps save as .apk; split apps save as .apks. Only share apps you're allowed to share.",
    )
    val edit = Hint(
        "help_edit", "Edit in APK Editor",
        "X-Ray only looks. Edit hands a copy of this app to APK Editor, another free Torus app, which can switch off adverts and trackers or take out permissions.",
        listOf(
            "The edited copy is signed with a different key, so the original has to be uninstalled first. That deletes the app's saved data, and it won't get Play Store updates.",
            "Some apps refuse to run once changed, mainly banking apps and online games, and online games may ban accounts.",
            "Changing an app usually goes against its terms of use. Only edit apps for your own use.",
        ),
    )
    val search = Hint(
        "help_search", "Search before you install",
        "Find any app and see its score before it's on your phone. The search happens on this phone, so nobody can see what you looked up.",
    )
    val appLock = Hint(
        "help_app_lock", "App lock",
        "Asks for your fingerprint, face or screen lock before X-Ray opens. It uses your phone's own lock. X-Ray never sees or stores it.",
        listOf("Also hides X-Ray's contents in the recent-apps view and blocks screenshots while it's on."),
    )
    val report = Hint(
        "help_report", "Security report",
        "A tidy PDF of everything the X-ray found: score, security checks, every permission, advertising and tracking kits, open parts and the signature. Made on your phone. Save it, print it or send it.",
    )
}
