<p align="center">
  <img src="docs/brand/logo.svg" width="120" alt="Tandem logo"/>
</p>

<h1 align="center">Tandem</h1>

<p align="center">
  <b>Your Galaxy Watch. Your iPhone. In tandem.</b><br/>
  An open-source bridge that makes a Wear OS watch feel at home on iOS.
</p>

<p align="center">
  <a href="LICENSE"><img alt="License: MIT" src="https://img.shields.io/badge/license-MIT-blue.svg"></a>
  <img alt="Platform: Wear OS" src="https://img.shields.io/badge/platform-Wear%20OS%204%2B-green">
  <img alt="iOS: 16+" src="https://img.shields.io/badge/iOS-16%2B-lightgrey">
</p>

---

## What Tandem does

Tandem pairs a Galaxy Watch (Wear OS 4+, tested on Watch 5 Pro) with an iPhone
over Bluetooth and brings the two platforms together:

| Feature | How |
|---|---|
| **iPhone notifications on the watch** | ANCS — with real per-app icons |
| **Answer / decline calls** | ANCS notification actions |
| **Call audio on the watch speaker/mic** | Classic-BT hands-free link |
| **Canned SMS / WhatsApp replies** | watch → GATT → iOS Shortcuts |
| **Music control + album artwork** | AMS remote commands + artwork streamed back over GATT |
| **Health sync into Apple Health** | Health Services passive listener → iOS companion app |
| **Ring iPhone, camera shutter, battery readout** | custom GATT command channel |
| **Now-playing pill on the watch face** | Wear OS ongoing activity |

<p align="center">
  <img src="docs/screenshots/demo.gif" width="280" alt="Tandem running on the watch"/> &nbsp;
  <img src="docs/screenshots/notifications.png" width="280" alt="Notifications on the watch"/>
</p>

## Repository layout

```
watch/        Wear OS app (Kotlin, Jetpack Compose for Wear, Nordic BLE)
ios/Tandem/   iOS companion app (SwiftUI, CoreBluetooth peripheral)
docs/         Brand assets and screenshots
SPEC.md       Architecture + protocol documentation
SETUP.md      End-to-end pairing and feature setup
tasks/plan.md Roadmap
```

## Quick start

See **[SETUP.md](SETUP.md)** — the short version:

1. Build + sideload the watch APK (`./gradlew assembleRelease` → `adb install`).
2. Open Tandem on the watch → **Pair iPhone** → accept the iOS pairing dialog.
   ANCS works from this point — no iOS app needed.
3. Install the iOS companion for health sync, artwork, ring, camera, and
   replies (Xcode, any Apple ID).
4. Optional: enable **Calls** on the watch's Bluetooth settings for speaker/mic
   calls; install the two Shortcuts in SETUP.md for message replies.

## Architecture in one paragraph

The watch is a BLE *central*: it consumes Apple's ANCS (notification source,
data source, control point) and AMS (remote commands, entity updates) services,
plus a custom `E5B00001-…` GATT service the iOS companion app hosts for health
packets, one-byte commands (ring/camera/battery/artwork), and reply relays.
Everything else — icons, rings, replies — is rendered or routed on-device;
there is no cloud dependency.

## Contributing

Smart people welcome. See **[CONTRIBUTING.md](CONTRIBUTING.md)** — good first
issues are labeled `good first issue`. The roadmap in `tasks/plan.md` lists
ideas from watch-face complications to voice replies.

## License

[MIT](LICENSE) — Copyright © 2026 Evoveo Tech.
