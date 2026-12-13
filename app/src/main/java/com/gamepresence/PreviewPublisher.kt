package com.gamepresence

import com.gamepresence.GameInfo
import com.gamepresence.Publisher
import com.gamepresence.RingLog

/**
 * Used when the Discord Social SDK is not bundled (or no application id is set).
 * Keeps the whole detection pipeline testable without Discord at all.
 */
class PreviewPublisher(private val log: RingLog) : Publisher {

    override val name: String = "Preview"
    override var status: String = "setup incomplete — nothing is sent to Discord"
        private set

    override fun start() {
        log.add("Publisher: preview mode active")
    }

    override fun publish(game: GameInfo) {
        status = "would show: ${game.name}"
        log.add("Preview → Playing ${game.name}  (${game.pkg})")
    }

    override fun clear() {
        status = "idle"
        log.add("Preview → cleared presence")
    }

    override fun stop() = Unit
}
