package com.gamepresence

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper

/**
 * Polls UsageStats for the app currently in the foreground.
 *
 * There is no push notification for "another app came to the front" unless you
 * run an AccessibilityService with its extra permission. Polling every 1.5s is
 * a deliberate trade: it costs almost nothing in battery and it survives the
 * launcher, app switches, and games that change activities constantly.
 */
class ForegroundWatcher(
    private val context: Context,
    private val onForeground: (String) -> Unit,
) {

    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var cached: String? = null
    private val homePackages: Set<String> by lazy { resolveHomePackages() }

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            try {
                val pkg = currentPackage()
                if (pkg != null && pkg != cached) {
                    cached = pkg
                    onForeground(pkg)
                }
            } catch (t: Throwable) {
                App.log.add("watcher: ${t.javaClass.simpleName} ${t.message ?: ""}")
            }
            handler.postDelayed(this, INTERVAL_MS)
        }
    }

    fun start() {
        if (running) return
        running = true
        handler.post(tick)
    }

    fun stop() {
        running = false
        handler.removeCallbacks(tick)
    }

    private fun currentPackage(): String? {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return null
        val now = System.currentTimeMillis()

        // A rolling window keeps whichever app resumed most recently, so a game
        // that has been open for an hour is still reported.
        val events = usm.queryEvents(now - WINDOW_MS, now)
        val e = UsageEvents.Event()
        var latest: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            @Suppress("DEPRECATION")
            if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                latest = e.packageName
            }
        }
        if (latest != null) {
            cached = latest
            return latest
        }

        // Cold start of the service while something is already open: fall back
        // to the most recently used app of the last hour.
        if (cached != null) return cached
        return mostRecent(now)
    }

    private fun mostRecent(now: Long): String? {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return null
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 60 * 60_000, now)
            ?: return null
        val best = stats.maxByOrNull { it.lastTimeUsed } ?: return null
        return best.packageName
    }

    /** Launchers keep resuming; they should not clear presence on their own. */
    fun isHome(pkg: String): Boolean = pkg in homePackages

    private fun resolveHomePackages(): Set<String> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return try {
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
                .mapNotNull { it.activityInfo?.packageName }
                .toSet()
        } catch (_: Throwable) {
            emptySet()
        }
    }

    companion object {
        private const val INTERVAL_MS = 1500L
        private const val WINDOW_MS = 60_000L
    }
}
