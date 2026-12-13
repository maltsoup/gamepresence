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
}

object PublisherFactory {

    fun create(context: Context, prefs: Prefs, log: RingLog): Publisher {
        val appId = prefs.appId
        if (appId.isBlank()) {
            log.add("Publisher: no Discord application id set — preview mode")
            return PreviewPublisher(log)
        }
        if (!appId.toLongOrNull().let { it != null && it > 0 }) {
            log.add("Publisher: application id is not numeric — preview mode")
            return PreviewPublisher(log)
        }
        val sdk = SdkPublisher.create(appId, log)
        if (sdk != null) return sdk
        log.add("Publisher: Social SDK not found in the APK — preview mode")
        return PreviewPublisher(log)
    }
}
