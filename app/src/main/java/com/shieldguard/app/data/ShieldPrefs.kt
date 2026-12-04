package com.shieldguard.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BlockedEntry(
    val domain: String,
    val company: String,
    val category: BlockCategory,
    val count: Int
)

data class ShieldState(
    val isRunning: Boolean = false,
    val pauseUntilMillis: Long = 0L,
    val trackersBlocked: Int = 0,
    val adsBlocked: Int = 0,
    val scamsBlocked: Int = 0,
    val pausedPackages: Set<String> = ShieldPrefs.DEFAULT_PAUSED_APPS,
    val recentBlocked: List<BlockedEntry> = emptyList()
) {
    val totalBlocked: Int get() = trackersBlocked + adsBlocked + scamsBlocked
    // Rough estimate: ~18 KB saved per blocked tracker/ad request
    val estimatedDataSavedMb: Double get() = (totalBlocked * 18.0) / 1024.0
}

object ShieldPrefs {
    private const val PREF_NAME = "shieldguard_prefs"
    private const val KEY_PAUSED_APPS = "paused_apps"
    private const val KEY_TRACKERS = "count_trackers"
    private const val KEY_ADS = "count_ads"
    private const val KEY_SCAMS = "count_scams"

    // Pre-paused Bangladeshi MFS apps so they work smoothly out of the box
    val DEFAULT_PAUSED_APPS: Set<String> = setOf(
        "com.bKash.customerapp",
        "com.konasl.nagad",
        "com.dbbl.mbs.apps.main"
    )

    private val _state = MutableStateFlow(ShieldState())
    val state: StateFlow<ShieldState> = _state.asStateFlow()

    private val domainCounts = LinkedHashMap<String, BlockedEntry>()

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val savedPaused = prefs.getStringSet(KEY_PAUSED_APPS, null) ?: DEFAULT_PAUSED_APPS
        _state.value = _state.value.copy(
            trackersBlocked = prefs.getInt(KEY_TRACKERS, 0),
            adsBlocked = prefs.getInt(KEY_ADS, 0),
            scamsBlocked = prefs.getInt(KEY_SCAMS, 0),
            pausedPackages = savedPaused.toSet()
        )
    }

    fun setRunning(running: Boolean, pauseUntilMillis: Long = 0L) {
        _state.value = _state.value.copy(
            isRunning = running,
            pauseUntilMillis = pauseUntilMillis
        )
    }

    fun toggleAppPaused(context: Context, packageName: String) {
        val current = _state.value.pausedPackages.toMutableSet()
        if (current.contains(packageName)) {
            current.remove(packageName)
        } else {
            current.add(packageName)
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_PAUSED_APPS, current)
            .apply()
        _state.value = _state.value.copy(pausedPackages = current)
    }

    @Synchronized
    fun recordBlocked(context: Context, domain: String, match: TrackerMatch) {
        val cur = _state.value
        val nextTrackers = cur.trackersBlocked + if (match.category == BlockCategory.TRACKER) 1 else 0
        val nextAds = cur.adsBlocked + if (match.category == BlockCategory.AD) 1 else 0
        val nextScams = cur.scamsBlocked + if (match.category == BlockCategory.SCAM) 1 else 0

        val existing = domainCounts[domain]
        domainCounts[domain] = BlockedEntry(
            domain = domain,
            company = match.company,
            category = match.category,
            count = (existing?.count ?: 0) + 1
        )
        val topList = domainCounts.values.sortedByDescending { it.count }.take(25)

        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_TRACKERS, nextTrackers)
            .putInt(KEY_ADS, nextAds)
            .putInt(KEY_SCAMS, nextScams)
            .apply()

        _state.value = cur.copy(
            trackersBlocked = nextTrackers,
            adsBlocked = nextAds,
            scamsBlocked = nextScams,
            recentBlocked = topList
        )
    }

    @Synchronized
    fun resetStats(context: Context) {
        domainCounts.clear()
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_TRACKERS, 0)
            .putInt(KEY_ADS, 0)
            .putInt(KEY_SCAMS, 0)
            .apply()
        _state.value = _state.value.copy(
            trackersBlocked = 0,
            adsBlocked = 0,
            scamsBlocked = 0,
            recentBlocked = emptyList()
        )
    }
}
