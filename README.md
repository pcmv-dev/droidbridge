# DroidBridge (Android)

Android admin & desk-panel companion app for **[DroidBridge for Home Assistant](../droidbridge-ha)** — broker-free WebSocket control over your local or remote Home Assistant URL, with optional LAN-only enforcement and a direct local HTTP hook.

## Features

- **Broker-Free WebSocket Bridge:** Connects directly to `/api/droidbridge/ws/<device_id>` on Home Assistant (`LAN Only` with SSID lock or `Remote Auto` failover).
- **Essential Panel Controls:** Screen Wake/Sleep (Device Admin + Trampoline Activity), AMOLED Blackout Curtain (tap-to-dismiss pure-black overlay), Keep Awake, Brightness & Auto-Brightness, Media Volume & DND, Screen Timeout, Pinned App Launcher (e.g. PhoneBox), Text-to-Speech, Chime, and Routine Trigger notifications.
- **Live Telemetry:** Battery %, temperature, voltage, charging state, screen/lock state, Wi-Fi SSID & RSSI, IP address, foreground app, uptime, and permission health.
- **Optional LAN HTTP Hook:** Lightweight Bearer-authenticated local HTTP server (`:8771` default) restricted to private LAN/loopback addresses for direct workstation boot/shutdown scripts.
- **Titanium Neutral Material 3 UI:** Dark administrative theme with zero blue accents and a responsive 2-column landscape layout for tablets and docked phones.

## Build & Test

```bash
JAVA_HOME=/home/joel/Android/jdk17 ./gradlew testDebugUnitTest assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## License

MIT — see [LICENSE](LICENSE).
