package com.aviel.hometasks.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.aviel.hometasks.data.Prefs

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && Prefs(context).isConfigured) {
            SyncService.start(context)
        }
    }
}
