# Native bridge integration

The complete existing web app is copied to `app/src/main/assets/index.html`. The Android bridge is injected as `window.AndroidBridge` and `window.isNativeApp=true`.

To connect existing tracking buttons to native background tracking, add a native branch to the existing start handler:

```js
if (window.isNativeApp && window.AndroidBridge) {
  window.AndroidBridge.startNativeTracking();
  return;
}
```

For stop:

```js
if (window.isNativeApp && window.AndroidBridge) {
  window.AndroidBridge.stopNativeTracking();
  return;
}
```

The native service invokes `window.onNativeLocation(locationObject)` when the WebView is alive. Add a handler to merge those points into the app's GPS history. For a robust release, add a native bridge method that reads the full `tracking_log.json`, then merge idempotently by timestamp to recover points collected while the WebView was closed.
