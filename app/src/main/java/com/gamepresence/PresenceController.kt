package com.gamepresence

import android.content.Context
import android.os.Handler
import android.os.Looper

/**
 * Turns raw "foreground app changed" events into presence updates.
 *
 * Two timers matter:
 *  - a short settle delay, so splash screens, ad SDKs and permission dialogs
 *    never make it to Discord;
 *  - a longer grace period before clearing, so alt-tabbing to the home screen
 *    for a few seconds does not wipe your status.
 */
class PresenceController(
    private val context: Context,
    private val registry: GameRegistry,
    private val onChange: (GameInfo?) -> Unit,
) {

    private val handler = Handler(Looper.getMainLooper())

    var current: GameInfo? = null
        private set

    private var pending: GameInfo? = null

    private val commit = Runnable {
        val game = pending ?: return@Runnable
        if (current?.pkg == game.pkg) return@Runnable
        current = game
        App.prefs.lastGamePackage = game.pkg
        try {
            App.publisher.publish(game)
        } catch (t: Throwable) {
            App.log.add("publish error: ${t.message ?: t}")
        }
        onChange(game)
    }

    private val expire = Runnable {
        if (current == null) return@Runnable
        try {
            App.publisher.clear()
        } catch (_: Throwable) {
        }
        App.log.add("No game in foreground for ${GRACE_MS / 1000}s — presence cleared")
        current = null
        onChange(null)
    }

    fun onForeground(pkg: String) {
        handler.removeCallbacks(commit)

        if (NeverPublish.isExcluded(context, pkg)) {
            scheduleClear()
            return
        }

        val game = registry.resolve(pkg)
        if (game == null) {
            scheduleClear()
            return
        }

        handler.removeCallbacks(expire)
        pending = game
        if (current?.pkg == game.pkg) return
        App.log.add("Detected ${game.name} (${game.pkg})")
        handler.postDelayed(commit, SETTLE_MS)
    }

    /** Screen off means the game is not being played any more. */
    fun onScreenOff() {
        handler.removeCallbacks(commit)
        handler.removeCallbacks(expire)
        pending = null
        expire.run()
    }


    fun shutdown() {
        handler.removeCallbacks(commit)
        handler.removeCallbacks(expire)
        pending = null
        current = null
    }

    private fun scheduleClear() {
        handler.removeCallbacks(commit)
        pending = null
        if (current == null) return
        handler.removeCallbacks(expire)
        handler.postDelayed(expire, GRACE_MS)
    }

    companion object {
        private const val SETTLE_MS = 1_200L
        private const val GRACE_MS = 20_000L
    }
}
