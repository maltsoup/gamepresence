package com.gamepresence

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restarts detection after a reboot if the user had it switched on. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!App.prefs.detectionEnabled) return
        if (!UsageAccess.has(context)) return
        DetectService.start(context)
    }
}
