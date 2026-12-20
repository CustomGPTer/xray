// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.scan

enum class SdkKind(val label: String) { ADS("Advertising"), TRACKER("Tracker") }

enum class SdkCategory(val label: String) {
    AD_NETWORK("Ad network"), AD_MEDIATION("Ad mediation"), VIDEO_ADS("Video ads"), NATIVE_ADS("Content ads"),
    ANALYTICS("Analytics"), ATTRIBUTION("Install attribution"), CRASH("Crash reporting"),
    PROFILING("Profiling"), SOCIAL("Social SDK"), MESSAGING("Push / engagement"),
    SESSION_REPLAY("Session recording"), IDENTIFIER("Advertising ID"), PERFORMANCE("Performance monitoring"),
    LOCATION("Location tracking"), IDENTIFICATION("Identification"),
}

data class SdkSignature(
    val id: String,
    val name: String,
    val kind: SdkKind,
    val category: SdkCategory,
    val prefixes: List<String>,
    val about: String,
)

/**
 * Advertising and tracking SDKs, matched on the class names defined in an app's code, on the phone.
 * [builtIn] ships with the app; the signed daily pack can add more with [use].
 */
object SdkSignatures {
    private fun ads(id: String, name: String, cat: SdkCategory, about: String, vararg p: String) =
        SdkSignature(id, name, SdkKind.ADS, cat, p.toList(), about)
    private fun trk(id: String, name: String, cat: SdkCategory, about: String, vararg p: String) =
        SdkSignature(id, name, SdkKind.TRACKER, cat, p.toList(), about)

    val builtIn: List<SdkSignature> = listOf(
        // ---- Advertising ----
        ads("admob", "Google AdMob / Ad Manager", SdkCategory.AD_NETWORK, "Google's banner, interstitial and rewarded video ads.",
            "Lcom/google/android/gms/ads/MobileAds", "Lcom/google/android/gms/ads/AdView", "Lcom/google/android/gms/ads/AdRequest",
            "Lcom/google/android/gms/internal/ads/", "Lcom/google/android/gms/ads/interstitial/", "Lcom/google/android/gms/ads/rewarded/",
            "Lcom/google/android/gms/ads/nativead/", "Lcom/google/android/gms/ads/admanager/"),
        ads("ima", "Google IMA (video ads)", SdkCategory.VIDEO_ADS, "Pre-roll and mid-roll video adverts inside players.",
            "Lcom/google/ads/interactivemedia/"),
        ads("meta_an", "Meta Audience Network", SdkCategory.AD_NETWORK, "Facebook/Meta advertising network.",
            "Lcom/facebook/ads/"),
        ads("unity_ads", "Unity Ads", SdkCategory.AD_NETWORK, "Video and playable ads, common in games.",
            "Lcom/unity3d/ads/", "Lcom/unity3d/services/ads/"),
        ads("applovin", "AppLovin / MAX", SdkCategory.AD_MEDIATION, "Ad network and mediation layer that loads many other networks.",
            "Lcom/applovin/"),
        ads("ironsource", "ironSource / LevelPlay", SdkCategory.AD_MEDIATION, "Ad mediation used heavily in mobile games.",
            "Lcom/ironsource/", "Lcom/unity3d/mediation/"),
        ads("vungle", "Liftoff Vungle", SdkCategory.VIDEO_ADS, "Full-screen video adverts.", "Lcom/vungle/"),
        ads("chartboost", "Chartboost", SdkCategory.AD_NETWORK, "Game-focused interstitial and rewarded ads.", "Lcom/chartboost/"),
        ads("pangle", "Pangle (ByteDance)", SdkCategory.AD_NETWORK, "TikTok owner's advertising network.",
            "Lcom/bytedance/sdk/openadsdk/", "Lcom/bytedance/sdk/component/"),
        ads("mintegral", "Mintegral", SdkCategory.AD_NETWORK, "Programmatic ad network.", "Lcom/mbridge/msdk/", "Lcom/mintegral/"),
        ads("inmobi", "InMobi", SdkCategory.AD_NETWORK, "Mobile ad network.", "Lcom/inmobi/"),
        ads("startio", "Start.io", SdkCategory.AD_NETWORK, "Ad network that also collects location data.", "Lcom/startapp/"),
        ads("adcolony", "AdColony", SdkCategory.VIDEO_ADS, "Video ad network.", "Lcom/adcolony/"),
        ads("amazon_ads", "Amazon Publisher Services", SdkCategory.AD_NETWORK, "Amazon's mobile ads.",
            "Lcom/amazon/device/ads/", "Lcom/amazon/aps/"),
        ads("fyber", "DT Exchange (Fyber)", SdkCategory.AD_MEDIATION, "Digital Turbine ad exchange.",
            "Lcom/fyber/", "Lcom/digitalturbine/"),
        ads("smaato", "Smaato", SdkCategory.AD_NETWORK, "Ad exchange.", "Lcom/smaato/"),
        ads("yandex_ads", "Yandex Ads", SdkCategory.AD_NETWORK, "Yandex mobile ads.", "Lcom/yandex/mobile/ads/"),
        ads("huawei_ads", "Huawei Ads", SdkCategory.AD_NETWORK, "Huawei advertising kit.", "Lcom/huawei/hms/ads/"),
        ads("mopub", "MoPub", SdkCategory.AD_MEDIATION, "Retired Twitter ad mediation, still found in older apps.", "Lcom/mopub/"),
        ads("tapjoy", "Tapjoy", SdkCategory.AD_NETWORK, "Offer-wall and rewarded ads.", "Lcom/tapjoy/"),
        ads("ogury", "Ogury", SdkCategory.AD_NETWORK, "Ad network with its own consent screens.", "Lio/presage/", "Lcom/ogury/"),
        ads("pubnative", "Verve / PubNative", SdkCategory.AD_NETWORK, "Programmatic ads.", "Lnet/pubnative/"),
        ads("bigo", "Bigo Ads", SdkCategory.AD_NETWORK, "Bigo advertising network.", "Lsg/bigo/ads/"),
        ads("moloco", "Moloco", SdkCategory.AD_NETWORK, "Programmatic ads.", "Lcom/moloco/sdk/"),
        ads("criteo", "Criteo", SdkCategory.AD_NETWORK, "Retargeting ads.", "Lcom/criteo/"),
        ads("equativ", "Equativ (Smart AdServer)", SdkCategory.AD_NETWORK, "Ad server.", "Lcom/smartadserver/", "Lcom/equativ/"),
        ads("appodeal", "Appodeal", SdkCategory.AD_MEDIATION, "Ad mediation.", "Lcom/appodeal/"),
        ads("yahoo_ads", "Yahoo Mobile Ads", SdkCategory.AD_NETWORK, "Yahoo/Verizon ads.", "Lcom/verizon/ads/", "Lcom/yahoo/ads/"),
        ads("mytarget", "myTarget", SdkCategory.AD_NETWORK, "VK advertising network.", "Lcom/my/target/"),
        ads("hyprmx", "HyprMX", SdkCategory.VIDEO_ADS, "Rewarded video ads.", "Lcom/hyprmx/"),
        ads("teads", "Teads", SdkCategory.VIDEO_ADS, "In-article video ads.", "Ltv/teads/"),
        ads("outbrain", "Outbrain", SdkCategory.NATIVE_ADS, "\"Recommended for you\" content ads.", "Lcom/outbrain/"),
        ads("taboola", "Taboola", SdkCategory.NATIVE_ADS, "\"Around the web\" content ads.", "Lcom/taboola/"),
        ads("admost", "AdMost", SdkCategory.AD_MEDIATION, "Ad mediation.", "Ladmost/sdk/"),
        ads("kidoz", "Kidoz", SdkCategory.AD_NETWORK, "Ads in children's apps.", "Lcom/kidoz/"),
        ads("tappx", "Tappx", SdkCategory.AD_NETWORK, "Ad network.", "Lcom/tappx/"),
        ads("superawesome", "SuperAwesome", SdkCategory.AD_NETWORK, "Children's ad network.", "Ltv/superawesome/"),
        ads("pollfish", "Pollfish", SdkCategory.AD_NETWORK, "Paid survey ads.", "Lcom/pollfish/"),
        ads("adjoe", "adjoe", SdkCategory.AD_NETWORK, "Play-time rewarded ads that watch app usage.", "Lio/adjoe/"),
        ads("gamaigc", "Digital Turbine Ignite", SdkCategory.AD_NETWORK, "Pre-installed app promotion.", "Lcom/digitalturbine/ignite/"),

        // ---- Trackers ----
        trk("gaid", "Google Advertising ID", SdkCategory.IDENTIFIER, "Reads your resettable advertising ID used to profile you across apps.",
            "Lcom/google/android/gms/ads/identifier/"),
        trk("firebase_analytics", "Google Firebase Analytics", SdkCategory.ANALYTICS, "Records how you use the app and sends it to Google.",
            "Lcom/google/firebase/analytics/", "Lcom/google/android/gms/measurement/"),
        trk("google_analytics", "Google Analytics", SdkCategory.ANALYTICS, "Usage statistics sent to Google.", "Lcom/google/android/gms/analytics/"),
        trk("gtm", "Google Tag Manager", SdkCategory.ANALYTICS, "Remotely configured tracking tags.", "Lcom/google/android/gms/tagmanager/"),
        trk("crashlytics", "Google Crashlytics", SdkCategory.CRASH, "Crash reports with device details.",
            "Lcom/google/firebase/crashlytics/", "Lcom/crashlytics/"),
        trk("firebase_perf", "Firebase Performance", SdkCategory.PERFORMANCE, "App speed and network timing sent to Google.",
            "Lcom/google/firebase/perf/"),
        trk("fb_analytics", "Facebook Analytics", SdkCategory.ANALYTICS, "App events reported to Meta, even without a Facebook login.",
            "Lcom/facebook/appevents/", "Lcom/facebook/FacebookSdk"),
        trk("fb_login", "Facebook Login / Share", SdkCategory.SOCIAL, "Facebook sign-in and sharing.", "Lcom/facebook/login/", "Lcom/facebook/share/"),
        trk("appsflyer", "AppsFlyer", SdkCategory.ATTRIBUTION, "Tracks which advert led to the install.", "Lcom/appsflyer/"),
        trk("adjust", "Adjust", SdkCategory.ATTRIBUTION, "Install and advert attribution.", "Lcom/adjust/sdk/"),
        trk("branch", "Branch", SdkCategory.ATTRIBUTION, "Deep-link and install attribution.", "Lio/branch/"),
        trk("kochava", "Kochava", SdkCategory.ATTRIBUTION, "Attribution and audience data.", "Lcom/kochava/"),
        trk("singular", "Singular", SdkCategory.ATTRIBUTION, "Marketing attribution.", "Lcom/singular/sdk/"),
        trk("mixpanel", "Mixpanel", SdkCategory.ANALYTICS, "Detailed user behaviour analytics.", "Lcom/mixpanel/"),
        trk("amplitude", "Amplitude", SdkCategory.ANALYTICS, "Product analytics.", "Lcom/amplitude/"),
        trk("segment", "Segment", SdkCategory.ANALYTICS, "Collects events and forwards them to other services.",
            "Lcom/segment/analytics/"),
        trk("braze", "Braze", SdkCategory.MESSAGING, "Marketing messages and user profiling.", "Lcom/braze/", "Lcom/appboy/"),
        trk("onesignal", "OneSignal", SdkCategory.MESSAGING, "Push notifications and engagement tracking.", "Lcom/onesignal/"),
        trk("clevertap", "CleverTap", SdkCategory.MESSAGING, "Engagement and user profiling.", "Lcom/clevertap/"),
        trk("leanplum", "Leanplum", SdkCategory.MESSAGING, "Marketing automation.", "Lcom/leanplum/"),
        trk("airship", "Airship", SdkCategory.MESSAGING, "Push and engagement.", "Lcom/urbanairship/"),
        trk("sentry", "Sentry", SdkCategory.CRASH, "Error and crash reporting.", "Lio/sentry/"),
        trk("bugsnag", "Bugsnag", SdkCategory.CRASH, "Crash reporting.", "Lcom/bugsnag/"),
        trk("instabug", "Instabug", SdkCategory.CRASH, "Bug reports with screenshots.", "Lcom/instabug/"),
        trk("newrelic", "New Relic", SdkCategory.PERFORMANCE, "Performance monitoring.", "Lcom/newrelic/"),
        trk("datadog", "Datadog", SdkCategory.PERFORMANCE, "Monitoring and session data.", "Lcom/datadog/android/"),
        trk("appcenter", "Microsoft App Center", SdkCategory.ANALYTICS, "Analytics and crash reports.", "Lcom/microsoft/appcenter/"),
        trk("flurry", "Flurry", SdkCategory.ANALYTICS, "Yahoo analytics.", "Lcom/flurry/"),
        trk("comscore", "Comscore", SdkCategory.PROFILING, "Audience measurement.", "Lcom/comscore/"),
        trk("nielsen", "Nielsen", SdkCategory.PROFILING, "Audience measurement.", "Lcom/nielsen/"),
        trk("hms_analytics", "Huawei Analytics", SdkCategory.ANALYTICS, "Huawei usage analytics.", "Lcom/huawei/hms/analytics/"),
        trk("appmetrica", "AppMetrica", SdkCategory.ANALYTICS, "Yandex analytics.", "Lcom/yandex/metrica/", "Lio/appmetrica/"),
        trk("bugly", "Tencent Bugly", SdkCategory.CRASH, "Crash reporting.", "Lcom/tencent/bugly/"),
        trk("umeng", "Umeng", SdkCategory.ANALYTICS, "Alibaba analytics.", "Lcom/umeng/"),
        trk("smartlook", "Smartlook", SdkCategory.SESSION_REPLAY, "Records your screen activity inside the app.", "Lcom/smartlook/"),
        trk("uxcam", "UXCam", SdkCategory.SESSION_REPLAY, "Records sessions and taps.", "Lcom/uxcam/"),
        trk("fullstory", "FullStory", SdkCategory.SESSION_REPLAY, "Session recording.", "Lcom/fullstory/"),
        trk("heap", "Heap", SdkCategory.ANALYTICS, "Automatic event capture.", "Lcom/heapanalytics/", "Lio/heap/"),
        trk("pendo", "Pendo", SdkCategory.ANALYTICS, "Product analytics.", "Lsdk/pendo/"),
        trk("optimizely", "Optimizely", SdkCategory.ANALYTICS, "A/B testing that reports user behaviour.", "Lcom/optimizely/"),
        trk("localytics", "Localytics", SdkCategory.ANALYTICS, "Analytics and marketing.", "Lcom/localytics/"),
        trk("tiktok_sdk", "TikTok Business SDK", SdkCategory.ATTRIBUTION, "Reports app events to TikTok.", "Lcom/tiktok/"),
        trk("snap_kit", "Snap Kit", SdkCategory.SOCIAL, "Snapchat integration.", "Lcom/snap/"),
        trk("twitter_kit", "X / Twitter Kit", SdkCategory.SOCIAL, "Twitter integration.", "Lcom/twitter/sdk/"),
        trk("matomo", "Matomo", SdkCategory.ANALYTICS, "Self-hosted analytics.", "Lorg/matomo/"),
        trk("countly", "Countly", SdkCategory.ANALYTICS, "Analytics.", "Lly/count/"),
        trk("radar", "Radar", SdkCategory.PROFILING, "Location tracking and geofencing.", "Lio/radar/"),
        trk("foursquare", "Foursquare Pilgrim", SdkCategory.PROFILING, "Background location profiling.", "Lcom/foursquare/"),
        trk("cuebiq", "Cuebiq", SdkCategory.PROFILING, "Location data broker.", "Lcom/cuebiq/"),
        trk("huq", "Huq", SdkCategory.PROFILING, "Location data broker.", "Lio/huq/"),
    )

    @Volatile var current: SignatureSet = SignatureSet("builtin-1", builtIn)
        private set

    /**
     * Adds the daily pack's kits. An extra entry with a built-in id only adds its class prefixes to that kit,
     * so names and wording stay the same as APK Editor's while more of the kit's code is recognised.
     */
    fun use(version: String, extra: List<SdkSignature>) {
        val more = extra.filter { e -> builtIn.any { it.id == e.id } }.groupBy { it.id }
        val merged = builtIn.map { b -> more[b.id]?.let { m -> b.copy(prefixes = (b.prefixes + m.flatMap { it.prefixes }).distinct()) } ?: b }
        val ids = builtIn.map { it.id }.toSet()
        current = SignatureSet(version, merged + extra.filter { it.id !in ids }.distinctBy { it.id })
    }

    fun reset() { current = SignatureSet("builtin-1", builtIn) }

    val all: List<SdkSignature> get() = current.all
    val byId: Map<String, SdkSignature> get() = current.byId
    val version: String get() = current.version
    fun match(descriptor: String): SdkSignature? = current.match(descriptor)

    fun key(desc: String): String {
        var slashes = 0
        for (i in desc.indices) if (desc[i] == '/') { slashes++; if (slashes == 2) return desc.substring(0, i + 1) }
        return desc
    }
}

/** A set of signatures with a fast prefix index. The daily pack can swap in a bigger set. */
class SignatureSet(val version: String, val all: List<SdkSignature>) {
    val byId: Map<String, SdkSignature> = all.associateBy { it.id }

    /** Index by first two package segments ("Lcom/applovin/") for fast lookup; longest prefix first. */
    private val index: Map<String, List<Pair<String, SdkSignature>>> = buildMap<String, MutableList<Pair<String, SdkSignature>>> {
        for (s in all) for (p in s.prefixes) getOrPut(SdkSignatures.key(p)) { mutableListOf() }.add(p to s)
    }.mapValues { (_, v) -> v.sortedByDescending { it.first.length } }

    fun match(descriptor: String): SdkSignature? {
        val list = index[SdkSignatures.key(descriptor)] ?: return null
        for ((p, s) in list) if (descriptor.startsWith(p)) return s
        return null
    }
}
