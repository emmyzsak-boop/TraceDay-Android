package com.emmyzsak.daytrace

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.*
import android.webkit.WebView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.google.android.gms.location.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.*

class TrackingService : Service() {
    companion object {
        const val ACTION_START="com.emmyzsak.daytrace.START"; const val ACTION_STOP="com.emmyzsak.daytrace.STOP"; const val PREFS="daytrace_tracking_prefs"
        private const val CHANNEL="daytrace_tracking"; private const val NID=7102
    }
    private lateinit var fused: FusedLocationProviderClient
    private lateinit var prefs: android.content.SharedPreferences
    private var active=false; private var previous: Location?=null; private var totalKm=0.0
    override fun onCreate() { super.onCreate(); fused=LocationServices.getFusedLocationProviderClient(this); prefs=getSharedPreferences(PREFS, Context.MODE_PRIVATE); totalKm=prefs.getFloat("today_distance_km",0f).toDouble(); createChannel() }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if(intent?.action==ACTION_STOP) { stopTracking(); return START_NOT_STICKY }
        startTracking(); return START_STICKY
    }
    private fun startTracking() {
        val n=notification("Waiting for GPS fix…")
        if(Build.VERSION.SDK_INT>=29) ServiceCompat.startForeground(this,NID,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION) else startForeground(NID,n)
        prefs.edit().putBoolean("tracking_enabled",true).apply(); if(active)return
        val request=LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY,120000L).setMinUpdateIntervalMillis(30000L).setMinUpdateDistanceMeters(20f).setWaitForAccurateLocation(false).build()
        try { fused.requestLocationUpdates(request, callback, Looper.getMainLooper()); active=true } catch(_:SecurityException) { updateNotification("Location permission missing — open DayTrace") }
    }
    private val callback=object:LocationCallback(){ override fun onLocationResult(result: LocationResult) { result.locations.forEach { record(it) } } }
    private fun record(loc:Location) {
        val today=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date()); if(prefs.getString("distance_day",today)!=today) totalKm=0.0
        previous?.let { val km=it.distanceTo(loc).toDouble()/1000.0; if(km>=0.02 && km<5.0) totalKm+=km }; previous=loc
        val time=SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX",Locale.US).format(Date(loc.time.takeIf{it>0}?:System.currentTimeMillis()))
        val speed=if(loc.hasSpeed()) loc.speed*3.6 else 0.0
        prefs.edit().putString("last_lat",loc.latitude.toString()).putString("last_lng",loc.longitude.toString()).putString("last_time",time).putLong("last_epoch",loc.time).putString("last_speed",speed.toString()).putFloat("today_distance_km",totalKm.toFloat()).putString("distance_day",today).putBoolean("tracking_enabled",true).apply()
        val obj=JSONObject().put("lat",loc.latitude).put("lng",loc.longitude).put("time",time).put("speed",speed).put("accuracy",if(loc.hasAccuracy())loc.accuracy else JSONObject.NULL).put("distanceTodayKm",totalKm)
        try { val f=File(filesDir,"tracking_log.json"); val arr=if(f.exists()) try{JSONArray(f.readText())}catch(_:Exception){JSONArray()} else JSONArray(); arr.put(obj); f.writeText(arr.toString()) } catch(_:Exception){}
        LocationBus.webView?.post { LocationBus.webView?.evaluateJavascript("window.onNativeLocation && window.onNativeLocation($obj);",null) }
        val t=SimpleDateFormat("h:mm a",Locale.getDefault()).format(Date()); updateNotification("Last update: $t · ${"%.2f".format(Locale.US,totalKm)} km today")
    }
    private fun createChannel(){ if(Build.VERSION.SDK_INT>=26){ val c=NotificationChannel(CHANNEL,"DayTrace tracking",NotificationManager.IMPORTANCE_LOW).apply{description="Tracking status while DayTrace location tracking is active";setSound(null,null);enableVibration(false)}; getSystemService(NotificationManager::class.java).createNotificationChannel(c) } }
    private fun notification(text:String):Notification {
        val open=PendingIntent.getActivity(this,1,Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop=PendingIntent.getService(this,2,Intent(this,TrackingService::class.java).setAction(ACTION_STOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_menu_mylocation).setContentTitle("DayTrace is tracking").setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text)).setContentIntent(open).addAction(android.R.drawable.ic_media_pause,"Stop",stop).addAction(android.R.drawable.ic_menu_view,"Open App",open).setOngoing(true).setOnlyAlertOnce(true).setPriority(NotificationCompat.PRIORITY_LOW).setCategory(NotificationCompat.CATEGORY_SERVICE).build()
    }
    private fun updateNotification(text:String){getSystemService(NotificationManager::class.java).notify(NID,notification(text))}
    private fun stopTracking(){try{fused.removeLocationUpdates(callback)}catch(_:Exception){};active=false;prefs.edit().putBoolean("tracking_enabled",false).apply();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf()}
    override fun onBind(intent:Intent?):IBinder?=null
    override fun onTaskRemoved(rootIntent:Intent?){super.onTaskRemoved(rootIntent)}
}
object LocationBus { @Volatile var webView: WebView?=null }
