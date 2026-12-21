# DayTrace-Android

Native Android wrapper for DayTrace. Package: `com.emmyzsak.daytrace`.

The full existing DayTrace web app is included at `app/src/main/assets/index.html`. The Kotlin app loads it in a WebView, and a native foreground service records location while tracking is enabled. The service saves the latest fix in SharedPreferences and app-private `tracking_log.json`, and sends live fixes to `window.onNativeLocation(locationObject)` when the WebView is alive.

## Build

Open this folder in Android Studio, sync Gradle, then Build → Build APK. To use the included GitHub Actions workflow, generate and commit the Gradle wrapper files (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`) from Gradle 8.9 first; the workflow builds `assembleDebug` and uploads the APK artifact.

## Tracking notes

- Location updates requested at 2 minutes, minimum interval 30 seconds, high accuracy, minimum displacement 20m.
- Persistent low-importance notification includes Stop and Open App actions.
- BootReceiver attempts to restart tracking after reboot if `tracking_enabled` was saved as true.
- On Android 11+, background location must generally be granted manually in App info → Permissions → Location → Allow all the time. Android and phone manufacturers can still restrict background execution. Force-stop, permission revocation, disabled location, and battery management can interrupt tracking.
- The WebView can receive native points only while it exists. Native records are still saved when it is closed, but merging all native log entries into the web app timeline requires an additional bridge method and deduplication. The existing web app's GPS buttons need to call `AndroidBridge.startNativeTracking()` / `stopNativeTracking()` in native mode to switch from browser GPS to native tracking.
- GPS distance is an estimate and can be affected by drift. Place-name reverse geocoding and maps still use internet services from the web app.
- The PIN in the web app is not encryption. Keep device security enabled and export backups.
