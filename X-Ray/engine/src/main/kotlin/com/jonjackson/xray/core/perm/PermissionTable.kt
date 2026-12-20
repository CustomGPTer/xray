// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.perm


enum class Risk(val label: String, val rank: Int) { HIGH("High risk", 3), MEDIUM("Medium risk", 2), LOW("Low risk", 1), NONE("Harmless", 0) }

enum class PermGroup(val label: String) {
    LOCATION("Location"), CAMERA_MIC("Camera & microphone"), CONTACTS("Contacts & accounts"), PHONE("Phone & calls"),
    SMS("Messages"), STORAGE("Files & media"), SENSORS("Body sensors & activity"), CALENDAR("Calendar"),
    NEARBY("Nearby devices"), NETWORK("Internet & network"), SYSTEM("System control"), NOTIFY("Notifications"),
    BILLING("Payments"), OTHER("Other")
}

data class PermDescription(val title: String, val plain: String, val risk: Risk, val group: PermGroup, val mayCrash: Boolean = true)

/**
 * Plain-English explanations for the permissions people actually care about.
 * Unknown permissions fall back to the system's own label and protection level.
 */
object PermissionTable {
    private const val A = "android.permission."
    private fun p(n: String, t: String, d: String, r: Risk, g: PermGroup, crash: Boolean = true) = (A + n) to PermDescription(t, d, r, g, crash)

    val known: Map<String, PermDescription> = mapOf(
        p("ACCESS_FINE_LOCATION", "Precise location", "Can see exactly where you are, to within a few metres.", Risk.HIGH, PermGroup.LOCATION),
        p("ACCESS_COARSE_LOCATION", "Approximate location", "Can see roughly where you are (street or town).", Risk.MEDIUM, PermGroup.LOCATION),
        p("ACCESS_BACKGROUND_LOCATION", "Location all the time", "Can track your location even when you're not using the app.", Risk.HIGH, PermGroup.LOCATION),
        p("ACCESS_MEDIA_LOCATION", "Photo locations", "Can read where your photos were taken.", Risk.MEDIUM, PermGroup.LOCATION),
        p("CAMERA", "Camera", "Can take photos and record video.", Risk.HIGH, PermGroup.CAMERA_MIC),
        p("RECORD_AUDIO", "Microphone", "Can record audio through your microphone.", Risk.HIGH, PermGroup.CAMERA_MIC),
        p("READ_CONTACTS", "Read contacts", "Can read everyone in your contacts list.", Risk.HIGH, PermGroup.CONTACTS),
        p("WRITE_CONTACTS", "Change contacts", "Can add, edit or delete your contacts.", Risk.HIGH, PermGroup.CONTACTS),
        p("GET_ACCOUNTS", "See accounts", "Can see the accounts signed in on your phone.", Risk.MEDIUM, PermGroup.CONTACTS),
        p("READ_PHONE_STATE", "Phone status & identity", "Can read your phone number, network and call status.", Risk.MEDIUM, PermGroup.PHONE),
        p("READ_PHONE_NUMBERS", "Phone number", "Can read your phone number.", Risk.HIGH, PermGroup.PHONE),
        p("CALL_PHONE", "Make calls", "Can phone numbers without you dialling — this may cost money.", Risk.HIGH, PermGroup.PHONE),
        p("READ_CALL_LOG", "Read call history", "Can see who you've called and who called you.", Risk.HIGH, PermGroup.PHONE),
        p("WRITE_CALL_LOG", "Change call history", "Can edit or delete your call history.", Risk.HIGH, PermGroup.PHONE),
        p("ANSWER_PHONE_CALLS", "Answer calls", "Can answer incoming calls.", Risk.HIGH, PermGroup.PHONE),
        p("PROCESS_OUTGOING_CALLS", "Redirect calls", "Can see and redirect outgoing calls.", Risk.HIGH, PermGroup.PHONE),
        p("ADD_VOICEMAIL", "Add voicemail", "Can add voicemails.", Risk.MEDIUM, PermGroup.PHONE),
        p("USE_SIP", "Internet calling", "Can make SIP calls.", Risk.MEDIUM, PermGroup.PHONE),
        p("SEND_SMS", "Send texts", "Can send text messages — this may cost money.", Risk.HIGH, PermGroup.SMS),
        p("READ_SMS", "Read texts", "Can read all your text messages, including login codes.", Risk.HIGH, PermGroup.SMS),
        p("RECEIVE_SMS", "Receive texts", "Can see text messages as they arrive.", Risk.HIGH, PermGroup.SMS),
        p("RECEIVE_MMS", "Receive picture messages", "Can see picture messages as they arrive.", Risk.HIGH, PermGroup.SMS),
        p("RECEIVE_WAP_PUSH", "Receive WAP push", "Can receive network push messages.", Risk.MEDIUM, PermGroup.SMS),
        p("READ_EXTERNAL_STORAGE", "Read shared storage", "Can read files and photos on your phone's shared storage.", Risk.MEDIUM, PermGroup.STORAGE),
        p("WRITE_EXTERNAL_STORAGE", "Write shared storage", "Can create, change or delete files in shared storage.", Risk.MEDIUM, PermGroup.STORAGE),
        p("MANAGE_EXTERNAL_STORAGE", "All files access", "Can read and change every file on your phone.", Risk.HIGH, PermGroup.STORAGE),
        p("READ_MEDIA_IMAGES", "Photos", "Can see your photos.", Risk.MEDIUM, PermGroup.STORAGE),
        p("READ_MEDIA_VIDEO", "Videos", "Can see your videos.", Risk.MEDIUM, PermGroup.STORAGE),
        p("READ_MEDIA_AUDIO", "Music & audio", "Can see your audio files.", Risk.MEDIUM, PermGroup.STORAGE),
        p("READ_MEDIA_VISUAL_USER_SELECTED", "Selected photos", "Can see only the photos you pick.", Risk.LOW, PermGroup.STORAGE),
        p("BODY_SENSORS", "Body sensors", "Can read heart rate and other body sensors.", Risk.HIGH, PermGroup.SENSORS),
        p("BODY_SENSORS_BACKGROUND", "Body sensors in background", "Can read body sensors when not in use.", Risk.HIGH, PermGroup.SENSORS),
        p("ACTIVITY_RECOGNITION", "Physical activity", "Can tell if you're walking, driving or cycling.", Risk.MEDIUM, PermGroup.SENSORS),
        p("HIGH_SAMPLING_RATE_SENSORS", "Fast motion sensors", "Can read motion sensors at high speed.", Risk.LOW, PermGroup.SENSORS, false),
        p("READ_CALENDAR", "Read calendar", "Can see all your calendar events.", Risk.HIGH, PermGroup.CALENDAR),
        p("WRITE_CALENDAR", "Change calendar", "Can add or change calendar events.", Risk.HIGH, PermGroup.CALENDAR),
        p("BLUETOOTH_SCAN", "Find nearby devices", "Can scan for Bluetooth devices around you (can reveal location).", Risk.MEDIUM, PermGroup.NEARBY),
        p("BLUETOOTH_CONNECT", "Connect to devices", "Can connect to paired Bluetooth devices.", Risk.LOW, PermGroup.NEARBY),
        p("BLUETOOTH_ADVERTISE", "Be discoverable", "Can make your phone visible to nearby devices.", Risk.LOW, PermGroup.NEARBY),
        p("NEARBY_WIFI_DEVICES", "Nearby Wi-Fi devices", "Can find and connect to Wi-Fi devices near you.", Risk.MEDIUM, PermGroup.NEARBY),
        p("UWB_RANGING", "Ultra-wideband ranging", "Can measure distance to nearby devices.", Risk.LOW, PermGroup.NEARBY),
        p("BLUETOOTH", "Bluetooth", "Can use Bluetooth.", Risk.LOW, PermGroup.NEARBY, false),
        p("BLUETOOTH_ADMIN", "Bluetooth settings", "Can turn Bluetooth on and pair devices.", Risk.LOW, PermGroup.NEARBY, false),
        p("NFC", "NFC", "Can use near-field communication (tap to pay, tags).", Risk.LOW, PermGroup.NEARBY, false),
        p("INTERNET", "Internet access", "Can send and receive data over the internet — needed for ads and tracking.", Risk.MEDIUM, PermGroup.NETWORK, false),
        p("ACCESS_NETWORK_STATE", "See network status", "Can see whether you're on Wi-Fi or mobile data.", Risk.NONE, PermGroup.NETWORK, false),
        p("ACCESS_WIFI_STATE", "See Wi-Fi details", "Can see Wi-Fi network names, which can reveal location.", Risk.LOW, PermGroup.NETWORK, false),
        p("CHANGE_WIFI_STATE", "Change Wi-Fi", "Can turn Wi-Fi on/off and join networks.", Risk.LOW, PermGroup.NETWORK, false),
        p("CHANGE_NETWORK_STATE", "Change network", "Can change network connectivity.", Risk.LOW, PermGroup.NETWORK, false),
        p("POST_NOTIFICATIONS", "Notifications", "Can show notifications.", Risk.LOW, PermGroup.NOTIFY, false),
        p("SYSTEM_ALERT_WINDOW", "Draw over other apps", "Can show windows on top of other apps — sometimes abused for scams.", Risk.HIGH, PermGroup.SYSTEM, false),
        p("REQUEST_INSTALL_PACKAGES", "Install apps", "Can ask to install other apps.", Risk.HIGH, PermGroup.SYSTEM, false),
        p("REQUEST_DELETE_PACKAGES", "Uninstall apps", "Can ask to uninstall apps.", Risk.MEDIUM, PermGroup.SYSTEM, false),
        p("QUERY_ALL_PACKAGES", "See all apps", "Can see every app installed on your phone.", Risk.MEDIUM, PermGroup.SYSTEM, false),
        p("PACKAGE_USAGE_STATS", "App usage history", "Can see which apps you use and for how long.", Risk.MEDIUM, PermGroup.SYSTEM, false),
        p("BIND_ACCESSIBILITY_SERVICE", "Accessibility service", "Can read your screen and tap for you — very powerful.", Risk.HIGH, PermGroup.SYSTEM, false),
        p("BIND_NOTIFICATION_LISTENER_SERVICE", "Read notifications", "Can read all your notifications, including messages.", Risk.HIGH, PermGroup.SYSTEM, false),
        p("BIND_DEVICE_ADMIN", "Device admin", "Can lock or wipe your phone.", Risk.HIGH, PermGroup.SYSTEM, false),
        p("BIND_VPN_SERVICE", "VPN", "Can route all your internet traffic.", Risk.HIGH, PermGroup.SYSTEM, false),
        p("WRITE_SETTINGS", "Change system settings", "Can change system settings such as brightness.", Risk.MEDIUM, PermGroup.SYSTEM, false),
        p("RECEIVE_BOOT_COMPLETED", "Start at boot", "Can start itself when your phone turns on.", Risk.LOW, PermGroup.SYSTEM, false),
        p("FOREGROUND_SERVICE", "Run in foreground", "Can keep running with a notification.", Risk.LOW, PermGroup.SYSTEM, false),
        p("WAKE_LOCK", "Keep phone awake", "Can stop the phone from sleeping.", Risk.LOW, PermGroup.SYSTEM, false),
        p("VIBRATE", "Vibrate", "Can make the phone vibrate.", Risk.NONE, PermGroup.SYSTEM, false),
        p("USE_BIOMETRIC", "Fingerprint / face", "Can ask you to confirm with fingerprint or face.", Risk.NONE, PermGroup.SYSTEM, false),
        p("USE_FINGERPRINT", "Fingerprint", "Can ask you to confirm with fingerprint.", Risk.NONE, PermGroup.SYSTEM, false),
        p("SCHEDULE_EXACT_ALARM", "Exact alarms", "Can set alarms for exact times.", Risk.LOW, PermGroup.SYSTEM, false),
        p("USE_EXACT_ALARM", "Exact alarms", "Can set alarms for exact times.", Risk.LOW, PermGroup.SYSTEM, false),
        p("REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", "Ignore battery saving", "Can ask to run without battery limits.", Risk.LOW, PermGroup.SYSTEM, false),
        p("READ_PRIVILEGED_PHONE_STATE", "Privileged phone state", "System-only access to phone identifiers.", Risk.HIGH, PermGroup.PHONE),
        "com.google.android.gms.permission.AD_ID" to PermDescription("Advertising ID", "Can read your advertising ID to track you across apps.", Risk.HIGH, PermGroup.OTHER, false),
        "com.android.vending.BILLING" to PermDescription("In-app purchases", "Can offer in-app purchases through Google Play.", Risk.LOW, PermGroup.BILLING, false),
        "com.google.android.c2dm.permission.RECEIVE" to PermDescription("Push messages", "Can receive push messages from Google.", Risk.LOW, PermGroup.NOTIFY, false),
        "com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE" to PermDescription("Install referrer", "Can find out which advert or link led to the install.", Risk.MEDIUM, PermGroup.OTHER, false),
        "android.permission.ACCESS_ADSERVICES_AD_ID" to PermDescription("Ad services ID", "Can use Android's advertising ID service.", Risk.HIGH, PermGroup.OTHER, false),
        "android.permission.ACCESS_ADSERVICES_ATTRIBUTION" to PermDescription("Ad attribution", "Can report which ads you saw.", Risk.HIGH, PermGroup.OTHER, false),
        "android.permission.ACCESS_ADSERVICES_TOPICS" to PermDescription("Ad topics", "Can read interest topics Android infers about you.", Risk.HIGH, PermGroup.OTHER, false),
    )

    /**
     * Permissions TorusApps.com knows by their short name (whatever comes before it), with its risk levels,
     * so a permission counts the same on the phone as on the website.
     */
    val byShort: Map<String, PermDescription> = mapOf(
        "ACCESS_LOCAL_NETWORK" to PermDescription("Access local network devices", "Allows the app to access local network devices.", Risk.HIGH, PermGroup.NETWORK, true),
        "WRITE_SECURE_SETTINGS" to PermDescription("Change secure settings", "Can change protected system settings.", Risk.HIGH, PermGroup.SYSTEM, true),
        "CHANGE_WIFI_MULTICAST_STATE" to PermDescription("Wi-Fi multicast", "Can find devices such as TVs and speakers on your Wi-Fi.", Risk.LOW, PermGroup.NETWORK, false),
        "USE_FULL_SCREEN_INTENT" to PermDescription("Full-screen alerts", "Can show a full-screen alert, such as a ringing alarm.", Risk.LOW, PermGroup.SYSTEM, false),
        "FLASHLIGHT" to PermDescription("Torch", "Can turn the torch on and off.", Risk.NONE, PermGroup.CAMERA_MIC, false),
        "SET_WALLPAPER" to PermDescription("Set wallpaper", "Can change your wallpaper.", Risk.NONE, PermGroup.SYSTEM, false),
        "SET_WALLPAPER_HINTS" to PermDescription("Wallpaper size", "Can set wallpaper size hints.", Risk.NONE, PermGroup.SYSTEM, false),
        "SET_ALARM" to PermDescription("Set alarms", "Can set alarms in the clock app.", Risk.NONE, PermGroup.SYSTEM, false),
        "MODIFY_AUDIO_SETTINGS" to PermDescription("Change audio settings", "Can change volume and audio routing.", Risk.NONE, PermGroup.CAMERA_MIC, false),
        "DISABLE_KEYGUARD" to PermDescription("Turn off screen lock", "Can turn off the screen lock while the app is open.", Risk.MEDIUM, PermGroup.SYSTEM, false),
        "EXPAND_STATUS_BAR" to PermDescription("Pull-down panel", "Can open or close the pull-down panel.", Risk.NONE, PermGroup.SYSTEM, false),
        "TRANSMIT_IR" to PermDescription("Infrared", "Can use the phone's infrared blaster.", Risk.NONE, PermGroup.SYSTEM, false),
        "READ_SYNC_SETTINGS" to PermDescription("Read sync settings", "Can see whether accounts sync.", Risk.NONE, PermGroup.CONTACTS, false),
        "MANAGE_OWN_CALLS" to PermDescription("Its own calls", "Can handle calls it makes itself.", Risk.LOW, PermGroup.PHONE, false),
        "FOREGROUND_SERVICE_SPECIAL_USE" to PermDescription("Foreground service: special use", "Can keep running with a notification for a special job.", Risk.LOW, PermGroup.SYSTEM, false),
        "UPDATE_PACKAGES_WITHOUT_USER_ACTION" to PermDescription("Update itself", "Can update apps it installed without asking each time.", Risk.LOW, PermGroup.SYSTEM, false),
        "ENFORCE_UPDATE_OWNERSHIP" to PermDescription("Keep updates with this installer", "Can keep apps it installs updated only by itself.", Risk.LOW, PermGroup.SYSTEM, false),
        "KILL_BACKGROUND_PROCESSES" to PermDescription("Close other apps", "Can close apps running in the background.", Risk.LOW, PermGroup.SYSTEM, false),
        "CLEAR_APP_CACHE" to PermDescription("Clear caches", "Can clear other apps' caches.", Risk.LOW, PermGroup.SYSTEM, false),
        "REORDER_TASKS" to PermDescription("Reorder apps", "Can move its own screens to the front.", Risk.NONE, PermGroup.SYSTEM, false),
        "USE_CREDENTIALS" to PermDescription("Use accounts", "Can use sign-ins for accounts on the phone.", Risk.MEDIUM, PermGroup.SYSTEM, false),
        "MANAGE_ACCOUNTS" to PermDescription("Manage accounts", "Can add and remove accounts.", Risk.MEDIUM, PermGroup.CONTACTS, false),
        "AUTHENTICATE_ACCOUNTS" to PermDescription("Act as an account", "Can create and manage its own accounts.", Risk.MEDIUM, PermGroup.CONTACTS, false),
        "BIND_AUTOFILL_SERVICE" to PermDescription("Autofill", "Can fill in passwords and forms in other apps.", Risk.MEDIUM, PermGroup.SYSTEM, false),
        "BIND_INPUT_METHOD" to PermDescription("Keyboard", "Can see everything you type while you use it as your keyboard.", Risk.HIGH, PermGroup.SYSTEM, true),
        "BIND_QUICK_SETTINGS_TILE" to PermDescription("Quick-settings tile", "Can add a tile to the pull-down panel.", Risk.NONE, PermGroup.SYSTEM, false),
        "BIND_APPWIDGET" to PermDescription("Widgets", "Can show widgets.", Risk.NONE, PermGroup.SYSTEM, false),
        "BIND_WALLPAPER" to PermDescription("Live wallpaper", "Can be set as a live wallpaper.", Risk.NONE, PermGroup.SYSTEM, false),
        "BIND_NFC_SERVICE" to PermDescription("NFC card emulation", "Can act as an NFC card.", Risk.LOW, PermGroup.NEARBY, false),
        "BIND_JOB_SERVICE" to PermDescription("Background jobs", "Lets Android run its scheduled jobs.", Risk.NONE, PermGroup.SYSTEM, false),
        "BIND_CHOOSER_TARGET_SERVICE" to PermDescription("Share targets", "Can appear in the share menu.", Risk.NONE, PermGroup.SYSTEM, false),
        "BIND_REMOTEVIEWS" to PermDescription("Widget lists", "Can fill lists in its widgets.", Risk.NONE, PermGroup.SYSTEM, false),
        "BIND_TEXT_SERVICE" to PermDescription("Spell checker", "Can act as a spell checker.", Risk.LOW, PermGroup.SYSTEM, false),
        "BIND_VOICE_INTERACTION" to PermDescription("Voice assistant", "Can act as a voice assistant.", Risk.MEDIUM, PermGroup.SYSTEM, false),
        "MEDIA_CONTENT_CONTROL" to PermDescription("Control media", "Can control what other apps are playing.", Risk.LOW, PermGroup.STORAGE, false),
        "READ_MEDIA_VISUAL" to PermDescription("Photos and videos", "Can read photos and videos.", Risk.MEDIUM, PermGroup.STORAGE, false),
        "HIDE_OVERLAY_WINDOWS" to PermDescription("Hide overlays", "Can hide other apps' windows that draw over it, for safety.", Risk.NONE, PermGroup.SYSTEM, false),
        "DETECT_SCREEN_CAPTURE" to PermDescription("Notice screenshots", "Can tell when you take a screenshot of it.", Risk.NONE, PermGroup.SYSTEM, false),
        "ACCESS_NOTIFICATION_POLICY" to PermDescription("Do Not Disturb", "Can see and change Do Not Disturb.", Risk.LOW, PermGroup.NOTIFY, false),
        "INSTALL_SHORTCUT" to PermDescription("Home-screen shortcuts", "Can add shortcuts to the home screen.", Risk.NONE, PermGroup.SYSTEM, false),
        "FOREGROUND_SERVICE_DATA_SYNC" to PermDescription("Foreground service: data sync", "Can keep running with a notification while it syncs.", Risk.LOW, PermGroup.SYSTEM, false),
        "FOREGROUND_SERVICE_MEDIA_PLAYBACK" to PermDescription("Foreground service: playing", "Can keep playing with a notification.", Risk.LOW, PermGroup.SYSTEM, false),
        "FOREGROUND_SERVICE_MEDIA_PROJECTION" to PermDescription("Foreground service: screen capture", "Can keep capturing the screen with a notification.", Risk.MEDIUM, PermGroup.SYSTEM, false),
        "FOREGROUND_SERVICE_CAMERA" to PermDescription("Foreground service: camera", "Can keep using the camera with a notification.", Risk.MEDIUM, PermGroup.SYSTEM, false),
        "FOREGROUND_SERVICE_MICROPHONE" to PermDescription("Foreground service: microphone", "Can keep using the microphone with a notification.", Risk.MEDIUM, PermGroup.SYSTEM, false),
        "FOREGROUND_SERVICE_LOCATION" to PermDescription("Foreground service: location", "Can keep using location with a notification.", Risk.MEDIUM, PermGroup.SYSTEM, false),
        "FOREGROUND_SERVICE_HEALTH" to PermDescription("Foreground service: health", "Can keep counting with a notification.", Risk.LOW, PermGroup.SYSTEM, false),
        "FOREGROUND_SERVICE_CONNECTED_DEVICE" to PermDescription("Foreground service: devices", "Can stay connected to a device with a notification.", Risk.LOW, PermGroup.SYSTEM, false),
        "FOREGROUND_SERVICE_SYSTEM_EXEMPTED" to PermDescription("Foreground service: alarms", "Can keep running for alarms with a notification.", Risk.LOW, PermGroup.SYSTEM, false),
        "FOREGROUND_SERVICE_REMOTE_MESSAGING" to PermDescription("Foreground service: messaging", "Can keep messaging with a notification.", Risk.LOW, PermGroup.SYSTEM, false),
        "FOREGROUND_SERVICE_PHONE_CALL" to PermDescription("Foreground service: calls", "Can keep a call going with a notification.", Risk.LOW, PermGroup.SYSTEM, false),
        "FOREGROUND_SERVICE_FILE_MANAGEMENT" to PermDescription("Foreground service: files", "Can keep working on files with a notification.", Risk.LOW, PermGroup.SYSTEM, false),
        "FOREGROUND_SERVICE_SHORT_SERVICE" to PermDescription("Foreground service: short job", "Can finish a short job with a notification.", Risk.LOW, PermGroup.SYSTEM, false),
        "RUN_USER_INITIATED_JOBS" to PermDescription("Jobs you start", "Can finish long jobs you started.", Risk.LOW, PermGroup.SYSTEM, false),
        "CHECK_LICENSE" to PermDescription("Licence check", "Can check its Google Play licence.", Risk.NONE, PermGroup.BILLING, false),
        "C2D_MESSAGE" to PermDescription("Push messages", "Can receive push messages.", Risk.LOW, PermGroup.NOTIFY, false),
        "WAKE_UP" to PermDescription("Wake on message", "Can wake up when a push message arrives.", Risk.LOW, PermGroup.SYSTEM, false),
        "SYSTEM_EXEMPTED" to PermDescription("System exempted", "Can keep running when Android limits apps.", Risk.LOW, PermGroup.SYSTEM, false),
        "DUMP" to PermDescription("Debug info", "Can read debug information from the system.", Risk.MEDIUM, PermGroup.SYSTEM, false),
        "READ_LOGS" to PermDescription("System logs", "Can read the system log.", Risk.HIGH, PermGroup.SYSTEM, true),
        "MANAGE_MEDIA" to PermDescription("Manage media", "Can change or delete photos and videos without asking each time.", Risk.MEDIUM, PermGroup.STORAGE, false),
        "MANAGE_DOCUMENTS" to PermDescription("Documents", "Can manage documents through the system file picker.", Risk.LOW, PermGroup.STORAGE, false),
        "CAPTURE_AUDIO_OUTPUT" to PermDescription("Capture sound", "Can record the sound other apps are playing.", Risk.MEDIUM, PermGroup.CAMERA_MIC, false),
        "PROJECT_MEDIA" to PermDescription("Screen capture", "Can capture the screen.", Risk.MEDIUM, PermGroup.STORAGE, false),
        "SCHEDULE_EXACT_ALARM_PERMISSION" to PermDescription("Exact alarms", "Can set alarms for exact times.", Risk.LOW, PermGroup.SYSTEM, false),
        "TURN_SCREEN_ON" to PermDescription("Turn screen on", "Can turn the screen on, such as for an alarm.", Risk.NONE, PermGroup.SYSTEM, false),
        "SHOW_WHEN_LOCKED" to PermDescription("Show on lock screen", "Can show over the lock screen, such as an alarm.", Risk.NONE, PermGroup.SYSTEM, false),
    )

    /** The website's rule: the full name first, then the short name; null means the caller falls back. */
    fun lookup(name: String): PermDescription? = name.substringAfterLast('.').let { short -> known[name] ?: byShort[short] ?: knownByShort[short] }

    private val knownByShort: Map<String, PermDescription> by lazy { known.entries.associate { it.key.substringAfterLast('.') to it.value } }
}
