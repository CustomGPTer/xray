// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.scan

/**
 * Who makes each kit: the company name, its brand colour (for the lettered tile shown until the real logo arrives)
 * and the website the daily pack builder takes the real logo from.
 */
data class SdkBrand(val company: String, val colour: Long, val domain: String) {
    /** One letter (two for two-word names) for the stand-in tile. */
    val initials: String get() {
        val words = company.split(' ', '-', '/').filter { it.isNotBlank() && it[0].isLetterOrDigit() }
        return when {
            words.isEmpty() -> "?"
            words.size == 1 -> words[0].take(1).uppercase()
            else -> "${words[0][0]}${words[1][0]}".uppercase()
        }
    }
}

object SdkBrands {
    private const val GOOGLE = 0xFF4285F4
    private const val FIREBASE = 0xFFFFA000
    private const val META = 0xFF0866FF

    private val map: Map<String, SdkBrand> = mapOf(
        "admob" to SdkBrand("Google", GOOGLE, "admob.google.com"),
        "ima" to SdkBrand("Google", GOOGLE, "google.com"),
        "meta_an" to SdkBrand("Meta", META, "meta.com"),
        "unity_ads" to SdkBrand("Unity", 0xFF222C37, "unity.com"),
        "applovin" to SdkBrand("AppLovin", 0xFF0C7DF2, "applovin.com"),
        "ironsource" to SdkBrand("ironSource", 0xFF2D2D2D, "is.com"),
        "vungle" to SdkBrand("Liftoff", 0xFF00A1E0, "liftoff.io"),
        "chartboost" to SdkBrand("Chartboost", 0xFF5DAA4F, "chartboost.com"),
        "pangle" to SdkBrand("Pangle", 0xFF1660FF, "pangleglobal.com"),
        "mintegral" to SdkBrand("Mintegral", 0xFF00C4B3, "mintegral.com"),
        "inmobi" to SdkBrand("InMobi", 0xFF0E1C36, "inmobi.com"),
        "startio" to SdkBrand("Start.io", 0xFF7A2BF5, "start.io"),
        "adcolony" to SdkBrand("AdColony", 0xFF1A9BDB, "adcolony.com"),
        "amazon_ads" to SdkBrand("Amazon", 0xFFFF9900, "amazon.com"),
        "fyber" to SdkBrand("Digital Turbine", 0xFF0047BB, "digitalturbine.com"),
        "smaato" to SdkBrand("Smaato", 0xFF00B3E3, "smaato.com"),
        "yandex_ads" to SdkBrand("Yandex", 0xFFFC3F1D, "yandex.com"),
        "huawei_ads" to SdkBrand("Huawei", 0xFFCF0A2C, "huawei.com"),
        "mopub" to SdkBrand("MoPub", 0xFF1A1A1A, "x.com"),
        "tapjoy" to SdkBrand("Tapjoy", 0xFF6C3BFF, "tapjoy.com"),
        "ogury" to SdkBrand("Ogury", 0xFF1D1D58, "ogury.com"),
        "pubnative" to SdkBrand("Verve", 0xFF00D47E, "verve.com"),
        "bigo" to SdkBrand("Bigo", 0xFF00BCD4, "bigoads.com"),
        "moloco" to SdkBrand("Moloco", 0xFF2F4BFF, "moloco.com"),
        "criteo" to SdkBrand("Criteo", 0xFFFE5000, "criteo.com"),
        "equativ" to SdkBrand("Equativ", 0xFF5B2EFF, "equativ.com"),
        "appodeal" to SdkBrand("Appodeal", 0xFFE5242D, "appodeal.com"),
        "yahoo_ads" to SdkBrand("Yahoo", 0xFF6001D2, "yahoo.com"),
        "mytarget" to SdkBrand("myTarget", 0xFFFF2E2E, "target.my.com"),
        "hyprmx" to SdkBrand("HyprMX", 0xFF00A3FF, "hyprmx.com"),
        "teads" to SdkBrand("Teads", 0xFF1D1D1B, "teads.com"),
        "outbrain" to SdkBrand("Outbrain", 0xFFF26722, "outbrain.com"),
        "taboola" to SdkBrand("Taboola", 0xFF0056B3, "taboola.com"),
        "admost" to SdkBrand("AdMost", 0xFF1E88E5, "admost.com"),
        "kidoz" to SdkBrand("Kidoz", 0xFF7AC143, "kidoz.net"),
        "tappx" to SdkBrand("Tappx", 0xFFFF5A00, "tappx.com"),
        "superawesome" to SdkBrand("SuperAwesome", 0xFF2C1DFF, "superawesome.com"),
        "pollfish" to SdkBrand("Pollfish", 0xFF00B0FF, "pollfish.com"),
        "adjoe" to SdkBrand("adjoe", 0xFF3A1D6E, "adjoe.io"),
        "gamaigc" to SdkBrand("Digital Turbine", 0xFF0047BB, "digitalturbine.com"),
        "gaid" to SdkBrand("Google", GOOGLE, "google.com"),
        "firebase_analytics" to SdkBrand("Google Firebase", FIREBASE, "firebase.google.com"),
        "google_analytics" to SdkBrand("Google", 0xFFF9AB00, "analytics.google.com"),
        "gtm" to SdkBrand("Google", GOOGLE, "tagmanager.google.com"),
        "crashlytics" to SdkBrand("Google Firebase", FIREBASE, "firebase.google.com"),
        "firebase_perf" to SdkBrand("Google Firebase", FIREBASE, "firebase.google.com"),
        "fb_analytics" to SdkBrand("Meta", META, "facebook.com"),
        "fb_login" to SdkBrand("Meta", 0xFF1877F2, "facebook.com"),
        "appsflyer" to SdkBrand("AppsFlyer", 0xFF0BAFF0, "appsflyer.com"),
        "adjust" to SdkBrand("Adjust", 0xFF0A2E5C, "adjust.com"),
        "branch" to SdkBrand("Branch", 0xFF0075C9, "branch.io"),
        "kochava" to SdkBrand("Kochava", 0xFF1C2E4A, "kochava.com"),
        "singular" to SdkBrand("Singular", 0xFF6A35FF, "singular.net"),
        "mixpanel" to SdkBrand("Mixpanel", 0xFF7856FF, "mixpanel.com"),
        "amplitude" to SdkBrand("Amplitude", 0xFF1E61F0, "amplitude.com"),
        "segment" to SdkBrand("Segment", 0xFF52BD94, "segment.com"),
        "braze" to SdkBrand("Braze", 0xFF801ED7, "braze.com"),
        "onesignal" to SdkBrand("OneSignal", 0xFFE54B4D, "onesignal.com"),
        "clevertap" to SdkBrand("CleverTap", 0xFFE8412E, "clevertap.com"),
        "leanplum" to SdkBrand("Leanplum", 0xFF2C9FDC, "leanplum.com"),
        "airship" to SdkBrand("Airship", 0xFF0057FF, "airship.com"),
        "sentry" to SdkBrand("Sentry", 0xFF362D59, "sentry.io"),
        "bugsnag" to SdkBrand("Bugsnag", 0xFF4949E4, "bugsnag.com"),
        "instabug" to SdkBrand("Instabug", 0xFF0277BD, "instabug.com"),
        "newrelic" to SdkBrand("New Relic", 0xFF1CE783, "newrelic.com"),
        "datadog" to SdkBrand("Datadog", 0xFF632CA6, "datadoghq.com"),
        "appcenter" to SdkBrand("Microsoft", 0xFF0078D4, "microsoft.com"),
        "flurry" to SdkBrand("Flurry", 0xFF6001D2, "flurry.com"),
        "comscore" to SdkBrand("Comscore", 0xFF4F2D7F, "comscore.com"),
        "nielsen" to SdkBrand("Nielsen", 0xFF0059A6, "nielsen.com"),
        "hms_analytics" to SdkBrand("Huawei", 0xFFCF0A2C, "huawei.com"),
        "appmetrica" to SdkBrand("Yandex", 0xFFFC3F1D, "appmetrica.yandex.com"),
        "bugly" to SdkBrand("Tencent", 0xFF1E6FFF, "tencent.com"),
        "umeng" to SdkBrand("Umeng", 0xFFFF6A00, "umeng.com"),
        "smartlook" to SdkBrand("Smartlook", 0xFFFF6E57, "smartlook.com"),
        "uxcam" to SdkBrand("UXCam", 0xFF4F46E5, "uxcam.com"),
        "fullstory" to SdkBrand("FullStory", 0xFF4B2BB5, "fullstory.com"),
        "heap" to SdkBrand("Heap", 0xFF5D2BE5, "heap.io"),
        "pendo" to SdkBrand("Pendo", 0xFFE0006C, "pendo.io"),
        "optimizely" to SdkBrand("Optimizely", 0xFF0037FF, "optimizely.com"),
        "localytics" to SdkBrand("Localytics", 0xFF2B2D42, "localytics.com"),
        "tiktok_sdk" to SdkBrand("TikTok", 0xFF111111, "tiktok.com"),
        "snap_kit" to SdkBrand("Snap", 0xFFFFE100, "snap.com"),
        "twitter_kit" to SdkBrand("X", 0xFF111111, "x.com"),
        "matomo" to SdkBrand("Matomo", 0xFF3152A0, "matomo.org"),
        "countly" to SdkBrand("Countly", 0xFF0EC1AE, "count.ly"),
        "radar" to SdkBrand("Radar", 0xFF007AFF, "radar.com"),
        "foursquare" to SdkBrand("Foursquare", 0xFFF94877, "foursquare.com"),
        "cuebiq" to SdkBrand("Cuebiq", 0xFF00BFA5, "cuebiq.com"),
        "huq" to SdkBrand("Huq", 0xFF00A8E8, "huq.io"),
    )

    @Volatile private var extra: Map<String, SdkBrand> = emptyMap()

    /** Brands for kits that came with the daily pack. */
    fun use(more: Map<String, SdkBrand>) { extra = more }

    fun of(sdk: SdkSignature): SdkBrand = map[sdk.id] ?: extra[sdk.id] ?: fallback(sdk.name)

    fun all(): Map<String, SdkBrand> = extra + map

    /** A steady colour from the name so a kit always gets the same tile. */
    fun fallback(name: String): SdkBrand {
        val palette = longArrayOf(0xFF5B6CFF, 0xFF00A8A8, 0xFFE0567A, 0xFFE68A00, 0xFF7A52D1, 0xFF2E8BFF, 0xFF1FA463)
        val company = name.substringBefore(" (").substringBefore(" /").trim()
        return SdkBrand(company, palette[(company.hashCode() and 0x7fffffff) % palette.size], "")
    }
}
