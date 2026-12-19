# Spec: Bridge — Galaxy Watch ↔ iPhone companion

## Objective

Make a Samsung Galaxy Watch 5 Pro work with an iPhone 16 Pro Max like an Apple Watch, without any
Android phone in the loop day-to-day. Same approach as Orienlabs Bridge / Galaxios: the watch talks
to iOS's built-in Bluetooth services (ANCS, AMS, HFP) plus a custom BLE channel to a companion iOS
app for health sync and extras.

**V1 (watch app only, no iPhone app):** notifications (read + dismiss), incoming-call alerts,
media controls.
**V2 (adds iOS companion app):** Apple Health sync (steps, heart rate, sleep), ring phone, watch
battery status, camera shutter, contact sync.

Target user: the owner. Verification loop: agent compiles → user sideloads → user reports behaviour.

## Tech Stack

- **Watch app:** Kotlin, Jetpack Compose for Wear OS (`androidx.wear.compose`), coroutines/StateFlow.
  minSdk 30 (Wear OS 3.5) · targetSdk 35. Package `com.evoveo.bridge`.
- **iOS app:** SwiftUI + CoreBluetooth (peripheral role) + HealthKit. Min iOS 15.0.
- **References:** MIT-licensed `reference/watchbridge` and `reference/galaxios` — read-only,
  rewrite core, keep attribution.

## Commands

```bash
# Watch app
cd watch && ./gradlew assembleDebug        # build
cd watch && ./gradlew test                 # unit tests (protocol parsers)

# Sideload to watch (Wi-Fi ADB must be enabled on watch)
adb connect <watch-ip>:5555
adb -s <watch-ip>:5555 install -r app/build/outputs/apk/debug/app-debug.apk

# iOS app
xcodebuild -project ios/Bridge.xcodeproj -scheme Bridge \
  -destination 'platform=iOS Simulator' build
```

## Project Structure

```
watch/                    → Wear OS app (Kotlin + Compose for Wear OS)
  app/src/main/java/com/evoveo/bridge/
    ble/                  → scan, bond, GATT connection, state machine
    ancs/                 → ANCS protocol client + attribute parser
    ams/                  → AMS media client
    calls/                → HFP/call handling
    ui/                   → Compose screens (home, notifications, media, calls, settings)
ios/                      → iOS companion (SwiftUI) [v2]
reference/                → MIT open-source references (read-only, never shipped)
tasks/                    → plan.md, todo.md
SPEC.md                   → this file
```

## Code Style

Kotlin: official conventions, `StateFlow` for UI state, small single-purpose classes, protocol
parsers as pure functions (testable on JVM). Swift: SwiftUI + `ObservableObject`, `CoreBluetooth`
managers as thin wrappers.

## Testing Strategy

- JVM unit tests for all protocol parsers (ANCS attribute frames, AMS entities, framing).
- Compile check after every slice (`assembleDebug`).
- On-device behaviour verified by user (agent has no physical devices).

## Boundaries

- **Always:** compile after each slice; keep `reference/` isolated; one logical change per commit.
- **Ask first:** new dependencies beyond androidx/wear; paid accounts (Apple Developer $99/yr).
- **Never:** copy non-MIT code verbatim; claim "tested on device" before user verifies; commit
  keystores, provisioning profiles, or secrets.

## Watch Face: "Bridge Ultra" (Modular Ultra replica)

Replicate the Apple Watch Ultra **Modular Ultra** face (reference photo in conversation) on the
Galaxy Watch 5 Pro. Wear OS 5 only supports Watch Face Format, so the face is declarative
(`watchface/src/main/res/raw/watchface.xml`, WFF v1 for Wear OS 4+5 compat) and all live visuals
that WFF expressions can't produce come from `ComplicationDataSourceService` providers inside the
`app` module (`com.evoveo.bridge.complication`).

Layout (450×450 canvas):

- Elevation bezel ring: minor ticks, mirrored FT (left, 0–500) / M (right, 0–150) scales,
  orange accent ticks across the bottom arc, tangential numerals
- Top-left: date disc (weekday red-orange + day number) — native WFF
- Top-center: small image complication slot + red unread-notification badge slot
- Top-right: circular slot → Bridge compass provider (dial + `269° W`)
- Middle: large digital `hh:mm` (white) + orange `:ss`, `SYNC_TO_DEVICE` hour format
- Weather header + hourly forecast strip → Bridge weather provider (`PHOTO_IMAGE`,
  Open-Meteo over watch Wi-Fi, no API key; system-provider fallback text)
- Bottom row: activity-rings slot → Bridge rings provider (Health Services daily
  steps/calories/distance), center app-shortcut icon slot, right circular slot
  (default sunrise/sunset)
- Bottom center: elevation readout `≈ +66 M` → Bridge elevation provider
  (GPS altitude preferred, barometer fallback)

Boundaries:

- WFF cannot default a slot to a third-party provider → slots use sensible system-provider
  defaults; user assigns "Bridge" providers once via long-press → Edit (persists).
- No new deps beyond `androidx.wear.watchface:watchface-complications-data-source` (allowed:
  androidx/wear family). Weather via `HttpURLConnection` + `org.json` (both platform-bundled).
- Sideloaded WFF faces appear in the picker automatically on Wear OS 4+.

## Success Criteria

**V1**
- [ ] APK compiles, installs on Watch 5 Pro
- [ ] Watch scans for iPhone, iOS shows pairing dialog, bond succeeds
- [ ] iPhone notification appears on watch within ~2 s, dismiss syncs both ways
- [ ] Music play/pause/skip/volume works from watch
- [ ] Incoming call shows caller name/number, accept/reject works

**V2**
- [ ] Steps/heart rate write into Apple Health
- [ ] Ring-phone and camera shutter work
- [ ] Watch battery visible on iPhone

## Open Questions

- Watch's current Wear OS version (needs 4.0+/API 33 ideally; 3.5/API 30 tolerated)
- Apple ID availability for iOS sideloading (free = 7-day re-sign; paid = permanent)
- iOS background-refresh limits may require the companion app to re-launch periodically
