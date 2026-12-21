package com.emmyzsak.daytrace

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.webkit.*
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private val req = 4410
    private var asked = false
    private fun hasLocation() = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("SetJavaScriptEnabled") override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        web = WebView(this).apply {
            settings.javaScriptEnabled = true; settings.domStorageEnabled = true; settings.databaseEnabled = true
            settings.setGeolocationEnabled(true); settings.allowFileAccess = true; settings.allowContentAccess = true
            addJavascriptInterface(AndroidBridge(), "AndroidBridge")
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    view.evaluateJavascript("window.isNativeApp=true; if(window.dayTraceNativeReady)window.dayTraceNativeReady();", null)
                    LocationBus.webView = view
                    if (!asked) { asked = true; explainPermissions() }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) { callback.invoke(origin, hasLocation(), false) }
            }
            loadUrl("file:///android_asset/index.html")
        }
        LocationBus.webView = web
        setContentView(web)
    }
    private fun explainPermissions() {
        AlertDialog.Builder(this).setTitle("Allow DayTrace location")
            .setMessage("DayTrace uses location to record your route while tracking is on, including when your phone is locked. Choose Allow all the time in App permissions for background tracking, if Android offers it. Notifications show tracking status and provide a Stop button.")
            .setPositiveButton("Continue") { _, _ ->
                val p = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                if (Build.VERSION.SDK_INT >= 33) p.add(Manifest.permission.POST_NOTIFICATIONS)
                ActivityCompat.requestPermissions(this, p.toTypedArray(), req)
            }.setNegativeButton("Not now", null).show()
    }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == req && Build.VERSION.SDK_INT >= 30 && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_BACKGROUND_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            AlertDialog.Builder(this).setTitle("Enable background location").setMessage("To track your moves when the phone is locked, open App info → Permissions → Location and choose Allow all the time. Android may require this setting to be changed manually.")
                .setPositiveButton("Open settings") { _, _ -> startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) }.setNegativeButton("Later", null).show()
        }
    }
    inner class AndroidBridge {
        @JavascriptInterface fun startNativeTracking(): String {
            runOnUiThread { if (!hasLocation()) { Toast.makeText(this@MainActivity, "Allow location permission first", Toast.LENGTH_LONG).show(); explainPermissions() }
                else ContextCompat.startForegroundService(this@MainActivity, Intent(this@MainActivity, TrackingService::class.java).setAction(TrackingService.ACTION_START)) }
            return "{\"ok\":true}"
        }
        @JavascriptInterface fun stopNativeTracking(): String { runOnUiThread { startService(Intent(this@MainActivity, TrackingService::class.java).setAction(TrackingService.ACTION_STOP)) }; return "{\"ok\":true}" }
        @JavascriptInterface fun isTracking(): Boolean = getSharedPreferences(TrackingService.PREFS, MODE_PRIVATE).getBoolean("tracking_enabled", false)
        @JavascriptInterface fun getLastLocation(): String {
            val p = getSharedPreferences(TrackingService.PREFS, MODE_PRIVATE); val lat = p.getString("last_lat", null); val lng = p.getString("last_lng", null)
            if (lat == null || lng == null) return JSONObject().put("lat", JSONObject.NULL).put("lng", JSONObject.NULL).toString()
            return JSONObject().put("lat", lat.toDoubleOrNull() ?: JSONObject.NULL).put("lng", lng.toDoubleOrNull() ?: JSONObject.NULL).put("time", p.getString("last_time", "")).put("speed", p.getString("last_speed", "")).toString()
        }
    }
    override fun onBackPressed() { if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed() }
    override fun onDestroy() { LocationBus.webView = null; super.onDestroy() }
}
