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
| **iPhone notifications on the watch** | ANCS — with real per-app icons and **labeled action buttons** ("Accept", "Dismiss", "Like"…) |
| **Per-app alert controls** | mute / hide-content / VIP per app, quiet hours, VIPs punch through |
| **Focus (DND) sync** | iPhone Focus state mirrors to the watch — alerts stay quiet |
| **Notification history** | bounded on-watch log, survives restarts, includes suppressed alerts |
| **Wear OS tile** | glance at link state, iPhone battery, Focus, latest alert |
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

## Why Tandem over the paid apps

The Galaxy-Watch-on-iPhone space has a handful of products — all closed-source,
most paid or ad-supported, all cloud-tied. Tandem is the only one that is
**free, MIT-licensed, and local-only**: no account, no analytics, no
subscription, nothing leaves the devices except your own Bluetooth packets.

| | **Tandem** | Lynio ($10–40) | Merge ($4–6/mo) | Bridge (free + ads) |
|---|---|---|---|---|
| Notifications | ✅ + real action buttons + history | ✅ | ✅ | ✅ |
| Alert controls (mute/hide/VIP/quiet) | ✅ | partial | — | — |
| Focus / DND sync | ✅ | ✅ | — | — |
| Health → Apple Health | ✅ | ✅ | ✅ | paid tier |
| Call answer/audio | ✅ | ✅ | ✅ | ✅ |
| Camera shutter | ✅ (+ viewfinder planned) | — | ✅ | ✅ |
| True replies from the watch | [#16](https://github.com/evoveotech/tandem/issues/16) — MAP/PBAP (no app has this) | — | — | — |
| Siri from the watch | [#20](https://github.com/evoveotech/tandem/issues/20) | — | — | — |
| Watch dialer + favorites | [#21](https://github.com/evoveotech/tandem/issues/21) | calls only | ✅ | — |
| Internet sharing to watch | [#32](https://github.com/evoveotech/tandem/issues/32) | — | — | ✅ |
| **Price** | **Free** | $10–40 | $36–72/yr | ads / freemium |
| **Source** | **MIT** | closed | closed | closed |
| **Cloud/account** | **none** | required | required | analytics |

*Competitor rows reflect public feature listings as of Dec 2026 — tell us if
we got one wrong. Galaxios (MIT, sideload-only) is the open-source sibling
that proved MAP replies work; its implementation lives in our `reference/`.*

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

## What's next

A research pass (Dec 2026, `autoresearch/improve-261220-2108/`) mapped the
competitive landscape — including every feature in Orienlabs Bridge — plus the
EU DMA's iOS-opening features. The roadmap below is what fell out: Bridge
parity **plus** real MAP/PBAP replies, Siri, a real dialer, Focus sync, and
fall detection — free, open, and local-only (no analytics, no account). Full
PRDs live in that directory.

**Must-have**

- [#16](https://github.com/evoveotech/tandem/issues/16) **Real replies + contacts** — MAP/PBAP over Bluetooth Classic (reference code already in `reference/galaxios/classic/`)
- [#17](https://github.com/evoveotech/tandem/issues/17) **Background execution** — iOS 26 keeps companions alive after force-quit
- [#18](https://github.com/evoveotech/tandem/issues/18) ~~**Notification controls**~~ ✅ per-app mute/hide/VIP, quiet hours, action buttons, history — **shipped**; grouping + images next
- [#19](https://github.com/evoveotech/tandem/issues/19) **Deep health sync** — sleep stages, SpO2, HRV, GPS routes, auto-sync
- [#20](https://github.com/evoveotech/tandem/issues/20) **Siri button** — voice sessions over the existing HFP link (`AT+BVRA`)
- [#21](https://github.com/evoveotech/tandem/issues/21) **Watch dialer** — outbound calls (`ATD`) + Favourites tile
- [#22](https://github.com/evoveotech/tandem/issues/22) **ANCS reliability** — Service-Changed gating, GATT cache, bounded reconnect
- [#23](https://github.com/evoveotech/tandem/issues/23) **Find My Watch** — reverse ring + RSSI radar

**Nice-to-have**

- [#24](https://github.com/evoveotech/tandem/issues/24) ~~Focus/DND sync + Wear OS tile~~ ✅ **shipped** — Focus suppresses alerts; tile shows link/battery/Focus
- [#25](https://github.com/evoveotech/tandem/issues/25) Camera viewfinder (Wi-Fi Aware) + video/burst/countdown
- [#26](https://github.com/evoveotech/tandem/issues/26) iOS widget/Live Activity + weather push
- [#27](https://github.com/evoveotech/tandem/issues/27) Turn-by-turn nav card + Shortcut runner
- [#32](https://github.com/evoveotech/tandem/issues/32) Internet sharing — watch surfs through the iPhone
- [#33](https://github.com/evoveotech/tandem/issues/33) Multi-watch support
- [#34](https://github.com/evoveotech/tandem/issues/34) CarPlay-resilient connection profiles
- [#35](https://github.com/evoveotech/tandem/issues/35) iPhone-side watch settings (language, time, complications)
- [#36](https://github.com/evoveotech/tandem/issues/36) Reminders sync

**Moonshot**

- [#28](https://github.com/evoveotech/tandem/issues/28) Fall detection → SOS dial (experimental)
- [#29](https://github.com/evoveotech/tandem/issues/29) EU Notification Forwarding (`AccessoryNotifications`)
- [#30](https://github.com/evoveotech/tandem/issues/30) Clipboard, calendar, file manager (galaxios parity)
- [#31](https://github.com/evoveotech/tandem/issues/31) OTA watch-app updates — no more adb ritual

Suggested order: reliability (#22, #17) → ~~notification controls (#18)~~ ✅ →
MAP/PBAP (#16) → dialer (#21) → Siri (#20) → health (#19) → the rest.

## Contributing

Smart people welcome. See **[CONTRIBUTING.md](CONTRIBUTING.md)** — good first
issues are labeled `good first issue`. The roadmap in `tasks/plan.md` lists
ideas from watch-face complications to voice replies.

## License

[MIT](LICENSE) — Copyright © 2026 Evoveo Tech.
