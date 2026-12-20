# Research findings — Tandem feature discovery

25 iterations across 5 categories. Full structured log: `results.tsv`.
Confidence: HIGH = 3+ sources or in-repo reference code · MEDIUM = 1-2 sources /
needs device validation.

## ICP challenges (Galaxy+iPhone owners)

1. **No real replies** — ANCS has no text-input channel; every competitor lists
   replies as "not yet"/premium. Galaxios solves it via MAP (Message Access
   Profile) — iOS treats the bonded device like a car kit. (HIGH)
2. **Reliability complaints dominate** — Merge: pairing flakiness, updates break
   the app, notifications silently stop; health sync "inconsistent/missing".
   Root causes are documented iOS traps (Service-Changed misuse, unserialized
   attribute bursts, sleep-list app killing). (HIGH)
3. **Setup friction** — ~1 hr with Merge incl. workarounds; Samsung officially
   supports zero Wear OS watches on iOS (Watch4+). (HIGH)
4. **No safety net** — Samsung fall detection/SOS needs Galaxy Wearable
   (Android-only). Apple Watch's fall detection is a stated differentiator. (MEDIUM)
5. **Double-buzz** — notifications fire on phone AND watch; no Focus awareness. (MEDIUM)

## Competitor gaps

- **Orienlabs Bridge** ($0/premium): per-app controls, grouping, dismiss-once,
  mute, notification history, sleep stages + GPS routes + auto health sync
  (premium), camera modes, file manager, contact sync, call handling, ring.
  Premium tier = our free-tier target list.
- **Tandem Watch (tandemkit)**: QR-code pairing UX, VIP/quiet hours, "replies
  coming"; transparent limitation table — worth emulating for marketing honesty.
- **WeakBridge** (watch-app-only OSS): notification filters, categories, quiet
  hours, content hiding, repeat-alert limits — proves the filter UX is
  watch-side-only.
- **Galaxios (in-repo)**: `classic/` package — OBEX + MAP replies + PBAP
  contacts/recents + Favourites tile + clipboard/calendar/file sync + camera
  viewfinder. Largest harvestable codebase.
- **OpenFit/openwrist**: Samsung Health Sensor SDK for raw HRV/SpO2; weather push;
  OTA updates; TOTP on watch.
- **ANCS action surface**: positive/negative labels (archive/mark-read/like)
  exposed per notification — free parity feature nobody markets.

## Market trends (the strategic shift)

- **EU DMA (DMA.100203)**: Apple must open 9 connectivity features; shipped in
  iOS 26.x: Notification Forwarding w/ interactive replies + per-app selection
  (`AccessoryNotifications`, EU-only, one accessory at a time), proximity
  pairing, Live Activities on wearables (26.5), **Wi-Fi Aware framework**,
  NFC reader/writer, **background execution — worldwide**: companion survives
  force-quit + auto-reconnects; remaining measures in iOS 27 by end-2026.
- Implication: replies, images, persistent sync, high-bandwidth links are
  transitioning from "impossible" to "implementable" — first-mover window.

## UX & experience

- Siri over HFP is documented (`AT+XAPL`/`AT+APLSIRI?`/`AT+BVRA` → SCO session).
- `ATD<number>;`/`AT+BLDN` place outbound calls through iPhone SIM (verified).
- `INFocusStatusCenter.isFocused` readable with auth → DND mirroring.
- Wear OS Tiles (`Material3TileService`) = the glanceable surface (complications
  without a watch face — which was removed for battery reasons).
- Per-app haptics/VIP keywords/reminders are a whole app category (Feel The Wear,
  Custom Wear Notifications) — worth absorbing.
- Standalone reality: Spotify/YTM/Wi-Fi apps work without the phone — onboarding
  should teach this instead of leaving users to discover it.

## Revenue & growth

- Free-Apple-ID sideload: 7-day expiry (AltStore/SideStore auto-refresh);
  **HealthKit entitlements may fail on free signing** — document honestly.
- Competitor pricing: Merge $3.99/mo subscription (resented), WatchBridge $19
  one-time, Bridge freemium. Free+OSS is a real differentiator.
- Distribution stays sideload/TestFlight — ANCS apps exist on the App Store but
  pairing UX favors the sideload path for now.
