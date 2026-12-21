package com.emmyzsak.daytrace

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if(intent?.action != Intent.ACTION_BOOT_COMPLETED && intent?.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val prefs=context.getSharedPreferences(TrackingService.PREFS,Context.MODE_PRIVATE)
        if(prefs.getBoolean("tracking_enabled",false)) try { ContextCompat.startForegroundService(context,Intent(context,TrackingService::class.java).setAction(TrackingService.ACTION_START)) } catch(_:Exception){}
    }
}
