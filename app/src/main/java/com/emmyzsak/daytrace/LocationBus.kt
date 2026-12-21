package com.emmyzsak.daytrace

import android.webkit.WebView

/**
 * A lightweight in-process bridge used by TrackingService to publish fresh
 * location updates to the WebView when the activity is currently alive.
 * The service's JSON log remains the persistent record when the UI is closed.
 */
object LocationBus {
    @Volatile
    var webView: WebView? = null
}
