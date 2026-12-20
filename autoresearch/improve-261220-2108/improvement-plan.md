# Tandem — Improvement Plan (autoresearch:improve)

Generated: 2026-12-20 · Depth: deep (25 iterations, saturated)
ICP: Galaxy Watch + iPhone owners & Apple-ecosystem users who chose Galaxy hardware
Research dir: `autoresearch/improve-261220-2108/` (see results.tsv for evidence rows)

## Existing baseline (already implemented — excluded from ranking)
ANCS notifications + app icons, call answer/decline + HFP audio, canned replies via
iOS Shortcuts, AMS media + artwork, HealthKit sync (steps/HR/sleep), ring iPhone,
camera shutter, watch battery readout, now-playing pill, boot receiver.

## MUST-HAVE (ranked)

1. **Bluetooth Classic MAP + PBAP channel — real replies, contacts, call log** [HIGH]
   Galaxios (already in `reference/`) proves iOS exposes Message Access Profile and
   Phone Book Access Profile to bonded devices — sending iMessage/SMS "as if from a
   car" and syncing contacts/recents with zero companion-app involvement. This kills
   the single biggest gap vs Apple Watch AND removes the Shortcuts reply hack; the
   `classic/` sources (Obex.kt, MessageSender.kt, Phonebook.kt) are a starting point.

2. **iOS 26 background-execution + auto-reconnect adoption** [HIGH]
   Apple's worldwide (non-EU) iOS 26 changes keep a BT companion alive after
   force-quit and auto-reconnect when the watch returns — the fix for "sync silently
   dies" complaints that plague Merge. Mostly entitlement/config + state-restoration
   work in BleServer.swift.

3. **Notification control suite: per-app filters, quiet hours, content hiding, history** [HIGH]
   Every credible competitor (Bridge, WeakBridge, wear-bridge) ships per-app mute,
   quiet hours, hide-content-for-sensitive-apps, and searchable history. Watch-side
   filtering + a few iOS settings screens; no new protocol work needed.

4. **Deep health sync: sleep stages, SpO2, HRV, GPS workout routes, auto-sync** [HIGH]
   HealthKit accepts sleep-stage sessions, workout routes with GPS, SpO2 and
   heartbeat-series HRV — all premium-gated by Bridge and flaky in Merge. Samsung
   Health Sensor SDK (dev mode) gives raw data OpenFit already proves on Wear OS.

5. **Siri button on the watch (HFP voice recognition)** [HIGH, needs device check]
   Apple documents Siri over HFP: AT+APLSIRI? for status, AT+BVRA to open a Siri
   session over the existing hands-free link. Restores the voice-assistant hole
   every "Galaxy+iPhone" user feels; only AT-command work on top of current HFP.

6. **Watch dialer: ATD outbound calls + Favourites tile** [HIGH]
   HFP `ATD<number>;` and `AT+BLDN` place calls through the iPhone's SIM (verified
   on iPhone by btbridge). With PBAP contacts from #1 this is a full Phone screen:
   favorites, recents, dial — one tap to call.

7. **ANCS reliability hardening pack** [HIGH]
   Known iOS traps: subscribing to Service Changed then re-discovering without an
   indication gets you disconnected every ~30s; attribute bursts must be serialized;
   resubscribe epochs. Codify as unit-tested parser/state rules — cheap, testable
   on JVM, kills the top stability complaint.

8. **Find My Watch (reverse ring + proximity radar)** [HIGH]
   Competitors ship two-way find; Tandem only rings the phone. A ring command over
   the existing GATT channel + RSSI-based hot/cold meter in the iOS app is hours of
   work for a daily-use feature.

## NICE-TO-HAVE

9. **Focus/DND sync phone→watch** [MED-HIGH] — INFocusStatusCenter.isFocused (user-
   authorized) pushed over GATT; watch suppresses haptics + shows DND glyph. One-way.
10. **Tandem Wear OS Tile** [HIGH] — Material3TileService: connection state, iPhone
    battery, now-playing, tap-to-ring. Data from existing BLE service → local store.
11. **Per-app haptics, VIP keywords, notification reminders** [MEDIUM] — Feel The
    Wear/CustomWearNotifications parity; buzz-pattern editor, keyword alerts, re-buzz.
12. **Camera upgrades: countdown/burst/hold-to-shoot + live viewfinder** [MED-HIGH] —
    modes are easy; viewfinder needs Wi-Fi Aware (iOS 26 + Android NAN both exist).
13. **iOS widget + Live Activity for watch battery/connection** [HIGH] — Bridge ships
    Dynamic Island battery; WidgetKit + ActivityKit, iOS-side only.
14. **Weather + settings/config push to watch** [HIGH] — openwrist pattern: companion
    fetches weather/config, pushes over GATT; watch renders a weather screen/tile.
15. **Turn-by-turn nav card** [MEDIUM] — parse Apple/Google Maps notifications via
    ANCS into a direction-icon + haptic card; DwMap-style workaround, flaky by nature.
16. **Generalized Shortcut action runner** [MEDIUM] — Replier.swift generalized to
    "run named shortcut" actions (smart home, Focus toggle); foreground limits remain.
17. **OTA watch-app update via companion** [MEDIUM] — download APK over Wi-Fi Aware
    or BLE, sideload prompt on watch; kills the adb ritual for every release.
18. **Fall detection → SOS dial** [MEDIUM] — accelerometer fall heuristic → countdown
    → ATD to emergency contact/911. Fills Samsung's missing safety net on iPhone.
    Needs careful false-positive design.

## MOONSHOT

19. **EU Notification Forwarding (AccessoryNotifications)** [MEDIUM, EU-only] —
    interactive replies + images + Live Activities officially; framework live in iOS
    26.3+ but docs sparse and geo-gated. Architect the notification layer so this can
    slot in as a second backend alongside ANCS.
20. **Galaxios parity pack: clipboard sync, calendar sync, watch file manager** [MED]
21. **TOTP authenticator on watch** [LOW-MED] — secrets over Wi-Fi Aware; niche but
    sticky (openwrist ships it).
22. **"Standalone mode" onboarding** [LOW effort] — Wi-Fi auto-request on BLE loss,
    checklist of standalone apps (Spotify offline, YTM), LTE model guidance.
23. **Live Activities mirrored to watch** [LOW, EU-only] — depends on Apple docs for
    the iOS 26.5 wearable Live Activity path.

## Confidence note
HIGH = 3+ corroborating sources or in-repo reference code. MEDIUM = 1-2 sources or
needs on-device validation (agent has no hardware — everything lands as COMPILED
until you verify on the Watch 5 Pro + iPhone 16).

## Post-hoc: Orienlabs Bridge README parity check (added 2026-12-20)

Full README feature list mapped — coverage verdict:

| Bridge feature | Tandem status |
|---|---|
| Bidirectional notif sync/dismiss | SHIPPED |
| Rich previews (images, actions, quick replies) | Actions+images → #18 scope; replies → #16 (better: real MAP replies) |
| App grouping, per-app controls, history | #18 (expanded) |
| Health sync incl. real-time streaming | #19 (expanded) + body comp (better) |
| Media + artwork + bezel volume | SHIPPED |
| Contact sync | #16 PBAP (better: recents too) |
| Camera shutter + video modes | #25 (expanded; better: live viewfinder) |
| Auto-connect / service mode / battery opt | #17, #22 |
| Find device both ways | #23 |
| Watch app manager + screenshots | #30 (expanded) |
| **Internet sharing** | NEW issue #32 |
| **Multi-watch** (Pro) | NEW issue #33 |
| Analytics | Rejected by design — local-only is the differentiator |

## Post-hoc: Orienlabs Bridge README parity check (added 2026-12-20)

Full README feature list mapped — coverage verdict:

| Bridge feature | Tandem status |
|---|---|
| Bidirectional notif sync/dismiss | SHIPPED |
| Rich previews (images, actions, quick replies) | Actions+images -> #18 scope; replies -> #16 (better: real MAP replies) |
| App grouping, per-app controls, history | #18 (expanded) |
| Health sync incl. real-time streaming | #19 (expanded) + body comp (better) |
| Media + artwork + bezel volume | SHIPPED |
| Contact sync | #16 PBAP (better: recents too) |
| Camera shutter + video modes | #25 (expanded; better: live viewfinder) |
| Auto-connect / service mode / battery opt | #17, #22 |
| Find device both ways | #23 |
| Watch app manager + screenshots | #30 (expanded) |
| **Internet sharing** | NEW issue #32 |
| **Multi-watch** (Pro) | NEW issue #33 |
| Analytics | Rejected by design — local-only is the differentiator |
