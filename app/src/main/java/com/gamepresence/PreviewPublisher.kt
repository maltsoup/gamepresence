package com.gamepresence

/**
 * Used when the Discord Social SDK is not bundled in the APK.
 *
 * Detection still runs for real, and this reports exactly what would have been
 * sent — including which Discord application the presence would be published
 * under, which is useful when a game is missing from the catalogue.
 */
class PreviewPublisher(
    private val log: RingLog,
    private val overrideAppId: String? = null,
) : Publisher {

    override val name: String = "Detection only"
    override var status: String = "nothing sent — no SDK in this build"
        private set

    override fun start() {
        log.add("Publisher: detection only — this build has no Discord SDK")
    }

    override fun publish(game: GameInfo) {
        val appId = overrideAppId ?: game.discordId
        if (appId == null) {
            status = "${game.name} has no Discord application"
            log.add("Preview → ${game.name} (${game.pkg}) has no Discord app id; add one to publish it")
        } else {
            status = "would show ${game.name} · app $appId"
            log.add("Preview → Playing ${game.name}  (app $appId)")
        }
    }

    override fun clear() {
        status = "idle"
        log.add("Preview → cleared presence")
    }

    override fun stop() = Unit

    override fun canPublish(game: GameInfo): Boolean =
        overrideAppId != null || game.discordId != null
}
