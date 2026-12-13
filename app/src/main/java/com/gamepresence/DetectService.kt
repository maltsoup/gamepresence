package com.gamepresence

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder

/**
 * Keeps the detector alive while the user plays. Everything interesting happens
 * in [ForegroundWatcher] and [PresenceController]; this service is the lifecycle
 * that keeps them from being killed.
 */
class DetectService : Service() {

    private var watcher: ForegroundWatcher? = null
    private var controller: PresenceController? = null
    private var screenReceiver: BroadcastReceiver? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        App.publisher.start()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            App.prefs.detectionEnabled = false
            stopSelf()
            return START_NOT_STICKY
        }

        alive = true
        startForeground(NOTIFICATION_ID, buildNotification(null))

        if (watcher == null) {
            val registry = GameRegistry(App.prefs)
            val controller = PresenceController(this, registry) { game ->
                updateNotification(game)
            }
            this.controller = controller

            watcher = ForegroundWatcher(this) { pkg -> controller.onForeground(pkg) }.also { it.start() }
            registerScreenReceiver(controller)
            App.log.add("Detection service started")
        }

        App.prefs.detectionEnabled = true
        return START_STICKY
    }

    override fun onDestroy() {
        watcher?.stop()
        controller?.shutdown()
        App.publisher.clear()
        alive = false
        currentGame = null
        try {
            screenReceiver?.let { unregisterReceiver(it) }
        } catch (_: Throwable) {
        }
        App.log.add("Detection service stopped")
        super.onDestroy()
    }

    private fun registerScreenReceiver(controller: PresenceController) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_SCREEN_OFF) controller.onScreenOff()
            }
        }
        screenReceiver = receiver
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_OFF), Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.service_description)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun updateNotification(game: GameInfo?) {
        currentGame = game
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(game))
    }

    private fun buildNotification(game: GameInfo?): Notification {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, DetectService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(game?.let { "Playing ${it.name}" } ?: "Watching for games")
            .setContentText(App.publisher.name + " · " + App.publisher.status)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_notification),
                    "Stop",
                    stop
                ).build()
            )
            .build()
    }

    companion object {
        const val CHANNEL_ID = "detection"
        const val NOTIFICATION_ID = 41
        const val ACTION_STOP = "com.gamepresence.STOP"

        @Volatile
        var alive: Boolean = false
            private set

        @Volatile
        var currentGame: GameInfo? = null
            private set

        fun start(context: Context) {
            val intent = Intent(context, DetectService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, DetectService::class.java))
        }
    }
}
