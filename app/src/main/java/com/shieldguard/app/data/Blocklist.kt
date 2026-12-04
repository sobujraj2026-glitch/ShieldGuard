package com.shieldguard.app.data

enum class BlockCategory {
    TRACKER, AD, SCAM
}

data class TrackerMatch(
    val company: String,
    val description: String,
    val category: BlockCategory
)

object Blocklist {

    private val exactOrSuffixRules: Map<String, TrackerMatch> = mapOf(
        // Trackers & Analytics
        "app-measurement.com" to TrackerMatch("Google Firebase Analytics", "Records app taps, screens, and session time", BlockCategory.TRACKER),
        "google-analytics.com" to TrackerMatch("Google Analytics", "Tracks user activity across apps and sites", BlockCategory.TRACKER),
        "firebase-settings.crashlytics.com" to TrackerMatch("Google Crashlytics", "Collects device diagnostics and crash logs", BlockCategory.TRACKER),
        "appsflyer.com" to TrackerMatch("AppsFlyer", "Tracks app installs and marketing attribution", BlockCategory.TRACKER),
        "adjust.com" to TrackerMatch("Adjust", "Tracks mobile ad attribution and usage", BlockCategory.TRACKER),
        "branch.io" to TrackerMatch("Branch", "Deep-link and cross-app user tracking", BlockCategory.TRACKER),
        "aria.microsoft.com" to TrackerMatch("Microsoft telemetry", "Sends Microsoft usage telemetry data", BlockCategory.TRACKER),
        "in.appcenter.ms" to TrackerMatch("Microsoft App Center", "Collects app analytics and diagnostics", BlockCategory.TRACKER),
        "graph.instagram.com" to TrackerMatch("Meta Analytics", "Profiles behavior across Meta services", BlockCategory.TRACKER),
        "pixel.facebook.com" to TrackerMatch("Meta Pixel", "Tracks visits and ad conversions", BlockCategory.TRACKER),
        "log-va.tiktokv.com" to TrackerMatch("ByteDance Telemetry", "Tracks watch time and device fingerprint", BlockCategory.TRACKER),
        "onesignal.com" to TrackerMatch("OneSignal", "Notification and user engagement tracker", BlockCategory.TRACKER),
        "sentry.io" to TrackerMatch("Sentry", "Error and performance telemetry", BlockCategory.TRACKER),
        "mixpanel.com" to TrackerMatch("Mixpanel", "Event-level user behavior analytics", BlockCategory.TRACKER),
        "amplitude.com" to TrackerMatch("Amplitude", "Product usage and funnel tracking", BlockCategory.TRACKER),

        // Ad Networks
        "doubleclick.net" to TrackerMatch("Google DoubleClick Ads", "Serves targeted ads and tracks clicks", BlockCategory.AD),
        "googlesyndication.com" to TrackerMatch("Google AdSense / AdMob", "Mobile ad network", BlockCategory.AD),
        "googleadservices.com" to TrackerMatch("Google Ads", "Ad conversion and retargeting server", BlockCategory.AD),
        "unityads.unity3d.com" to TrackerMatch("Unity Ads", "In-game video and banner ad tracker", BlockCategory.AD),
        "applovin.com" to TrackerMatch("AppLovin Ads", "Mobile game advertising network", BlockCategory.AD),
        "an.facebook.com" to TrackerMatch("Meta Audience Network", "In-app targeted advertising", BlockCategory.AD),
        "ads.twitter.com" to TrackerMatch("X (Twitter) Ads", "Social ad tracking server", BlockCategory.AD),
        "vungle.com" to TrackerMatch("Vungle Ads", "In-app video ad network", BlockCategory.AD),
        "ironsrc.com" to TrackerMatch("ironSource Ads", "Mobile game ad mediation tracker", BlockCategory.AD),
        "pangle.io" to TrackerMatch("Pangle Ads", "ByteDance ad network", BlockCategory.AD)
    )

    // Heuristic keywords for fake Bangladeshi MFS / banking phishing domains
    private val scamKeywords = listOf(
        "bkash-bonus", "bkash-offer", "bkash-win", "bkash-verify", "bkash-free",
        "nagad-bonus", "nagad-offer", "nagad-win", "nagad-verify",
        "rocket-bonus", "free-taka"
    )

    private val legitimateMfsDomains = setOf(
        "bkash.com", "nagad.com.bd", "dutchbanglabank.com"
    )

    fun match(rawDomain: String): TrackerMatch? {
        val domain = rawDomain.trim().lowercase().trimEnd('.')
        if (domain.isEmpty()) return null

        // Never block legitimate official banking domains
        if (legitimateMfsDomains.any { domain == it || domain.endsWith(".$it") }) {
            return null
        }

        // Check scam heuristics first
        if (scamKeywords.any { domain.contains(it) }) {
            return TrackerMatch(
                company = "Scam / Phishing Site",
                description = "Possible fake bKash/Nagad page. Never enter your PIN or OTP.",
                category = BlockCategory.SCAM
            )
        }

        // Exact or parent-domain match
        var candidate = domain
        while (true) {
            exactOrSuffixRules[candidate]?.let { return it }
            val dot = candidate.indexOf('.')
            if (dot < 0 || dot == candidate.lastIndex) break
            candidate = candidate.substring(dot + 1)
        }
        return null
    }
}
