package com.gamepresence

import android.content.Context

/**
 * Anything that can tell Discord "this user is playing X".
 *
 * Two implementations exist: the real one talks to Discord's Social SDK, the
 * preview one only writes to the in-app log. Both behave identically from the
 * detection engine's point of view.
 */
interface Publisher {
    val name: String
    val status: String
    fun start()
    fun publish(game: GameInfo)
    fun clear()
    fun stop()

    /** True when presence can actually be published for this game. */
    fun canPublish(game: GameInfo): Boolean
}

object PublisherFactory {

    fun create(context: Context, prefs: Prefs, log: RingLog): Publisher {
        val raw = prefs.appId.trim()
        val override = raw.takeIf { it.isNotEmpty() }?.takeIf { candidate ->
            val value = candidate.toLongOrNull()
            val valid = value != null && value > 0
            if (!valid) log.add("Publisher: '$candidate' is not a valid application id — ignoring it")
            valid
        }

        if (!SdkPublisher.available()) {
            log.add("Publisher: no Discord SDK in this build — detecting only")
            return PreviewPublisher(log, override)
        }
        return SdkPublisher(override, log).also { it.start() }
    }
}
