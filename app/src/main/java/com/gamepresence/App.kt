package com.gamepresence

import android.app.Application

class App : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = Prefs(this)
        log = RingLog()
        publisher = PublisherFactory.create(this, prefs, log)
    }

    companion object {
        lateinit var instance: App
        lateinit var prefs: Prefs
        lateinit var log: RingLog
        lateinit var publisher: Publisher

        /** Recreates the publisher after the app id changes. */
        fun rebuildPublisher() {
            try {
                publisher.stop()
            } catch (_: Throwable) {
            }
            publisher = PublisherFactory.create(instance, prefs, log)
        }
    }
}
