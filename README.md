# Dock — Offline Mesh Voice, Chat & Map

**Zero SIM. Zero Internet. Flight-Mode Ready.**

**Dock** is an offline-first Android mesh communication app designed for resilient peer-to-peer messaging, walkie-talkie voice calling, file sharing, and local radar/map awareness when cellular networks and mobile data are unavailable—including during natural disasters, remote expeditions, or Flight Mode (with Bluetooth & Wi-Fi enabled).

---

## Key Capabilities

- **Offline Mesh Discovery & Transport:** Uses Bluetooth Low Energy (BLE) + Wi-Fi Direct (`Google Nearby Connections P2P_CLUSTER`) for zero-internet peer discovery and direct device-to-device links.
- **Multi-Hop Relay Engine:** TTL-limited packet forwarding (`MeshRelayRouter`) with UUID deduplication so messages and SOS beacons can hop across intermediate Dock devices.
- **Live Street Map & Radar:** `osmdroid` Dark-Mode Street Map constrained to a 3 km operational radius around your live GPS/Fused fix, with an animated `RADAR ON / OFF` overlay and a dedicated **Live Nearby Radar** in the Friends tab.
- **Encrypted Chat & 25 MB File Sharing:** Offline text chats, voice notes, live location sharing, and arbitrary file transfers (PDF, DOCX, images, audio, video up to 25 MB) with SQLite local persistence (`DockLocalStore`).
- **Walkie-Talkie Speaker & Voice Call:** Real-time `AudioRecord` / `AudioTrack` offline audio engine (`OfflineAudioEngine`) with configurable speaker consent (`Allow Friends` vs `Ask First`).
- **Offline QR Pairing & Profiles:** Bundled ZXing QR generation & camera scanner (`zxing-android-embedded`) for offline friend verification, plus locked Name/Age profile and customizable avatar photo.
- **Emergency SOS Beacon:** 1.5-second hold-to-arm SOS broadcast with live coordinates across max relay hops.

---

## Architecture & Project Structure

```text
app/src/main/java/com/pulsemesh/app/
├── MainActivity.kt                  # App entry point & edge-to-edge Compose host
├── data/
│   └── DockLocalStore.kt            # SQLite & preferences store (profile, messages)
├── location/
│   └── OfflineGpsTracker.kt         # Hybrid Fused + offline GPS_PROVIDER tracker
├── mesh/
│   ├── NearbyMeshManager.kt         # Nearby Connections BLE + Wi-Fi Direct transport
│   ├── MeshRelayRouter.kt           # TTL-limited multi-hop forwarding & dedup cache
│   └── ProximityBumpDetector.kt     # BLE RSSI proximity detection
├── model/
│   └── MockMeshData.kt              # Core UI models (MeshPeer, ChatThread, etc.)
├── service/
│   └── BlipForegroundService.kt     # Persistent foreground mesh & audio service
├── voice/
│   └── OfflineAudioEngine.kt        # Low-latency offline voice capture & playback
└── ui/
    ├── PulseMeshApp.kt              # Root navigation, splash, login & overlays
    ├── components/
    │   ├── PermissionGate.kt        # Runtime permissions + Location & BT prompts
    │   ├── PulseComponents.kt       # Liquid Glass cards, floating dock & controls
    │   └── PulseIcons.kt            # Custom lightweight vector/Canvas icons
    ├── screens/
    │   ├── MapScreen.kt             # 3 km Dark Street Map + Radar overlay
    │   ├── FriendsScreen.kt         # Live Nearby Radar, requests & peer discovery
    │   ├── ChatsScreen.kt           # Offline chats, voice rooms & 25 MB attachments
    │   ├── SosScreen.kt             # Emergency beacon & radio telemetry
    │   ├── VoiceCallOverlay.kt      # Full-screen live call / walkie-talkie UI
    │   ├── SettingsSheet.kt         # Profile photo, scannable QR, camera scanner
    │   └── AboutSheet.kt            # Mission & developer info
    └── theme/
        ├── Color.kt
        ├── Theme.kt
        └── Type.kt
```

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language & UI** | Kotlin, Jetpack Compose, Material 3 |
| **Offline Transport** | Google Play Services Nearby (`play-services-nearby`) |
| **Location** | Fused Location (`play-services-location`) + `LocationManager.GPS_PROVIDER` |
| **Maps** | `osmdroid` (`6.1.20`) with local tile caching |
| **QR Code** | `zxing-android-embedded` (`4.3.0`) |
| **Persistence** | Android SQLite (`SQLiteOpenHelper`) |
| **Target Compatibility** | Android 8.1+ (`minSdk 27`) to Android 15 (`targetSdk 35`) |

---

## Build & Run

### Prerequisites
- **Android Studio** (Ladybug or newer)
- **JDK 17+**
- **Android SDK 35**

### Build Debug APK
```bash
./gradlew assembleDebug
```
The generated APK will be located at:
```text
app/build/outputs/apk/debug/app-debug.apk
```

### Two-Device Offline Testing
1. Install the APK on two Android devices.
2. Grant Location, Bluetooth, Nearby Wi-Fi Devices, Microphone, and Camera permissions.
3. Turn on **Bluetooth**, **Wi-Fi**, and **Location** on both phones (works with no SIM card and in Flight Mode).
4. Open **Friends** to discover and pair with nearby Dock devices, or scan each other's QR code in **Profile / Settings**.

---

## Author

**Manik Shil**  
Built with the mission of keeping human communication alive when conventional networks fail.

## License

This project is licensed under the [MIT License](LICENSE).
