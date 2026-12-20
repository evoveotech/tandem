# PRD: iOS 26 background execution + auto-reconnect adoption

> Auto-generated from research findings. DECISION NEEDED items and LOW-confidence
> sections require your judgment.

## Problem statement
iOS suspends/kills the companion app, breaking health sync, ring-phone, and the
GATT command channel until the user re-opens it. Apple's iOS 26 DMA changes
(available WORLDWIDE, not EU-gated) keep Bluetooth-companion apps working after
force-quit and auto-reconnect devices returning to range — but only for apps that
adopt the new entitlement/behaviors.

## User stories
- As a user, I want health sync and ring-phone to keep working even if I swiped
  the app away weeks ago.
- As a user, I want the watch to reconnect automatically when I come home instead
  of re-pairing.

## Requirements
**Must**
- `bluetooth-peripheral` + `bluetooth-central` background modes declared (audit current Info.plist)
- CoreBluetooth state preservation/restoration (`CBPeripheralManager` +
  `CBCentralManager` restore identifiers, `willRestoreState` handling)
- Verify behavior under force-quit and Control-Center-BT-off on iOS 26.x
- Watch side: bounded backoff reconnect, no hot scan loop
**Should**
- Live Activity (iOS 26+) to hold foreground-level BLE privileges while backgrounded
- Telemetry/logging for "sync gaps" to measure improvement
**Could**
- Idle health-push scheduling via `BGProcessingTask` as belt-and-suspenders
**Won't**
- Promise uptime beyond what iOS guarantees (jetsam can still kill us)

## Acceptance criteria
- After force-quitting Tandem, watch still connects for ring/health within ~30 s
- After BT toggle off/on in Control Center, link restores without opening the app
- No regression: foreground battery/network impact unchanged

## Technical approach (suggested starting points)
`ios/Tandem/BleServer.swift`: add restore identifiers to `CBPeripheralManager`/
`CBCentralManager` init, implement `willRestoreState`. Add `bluetooth-peripheral`
to UIBackgroundModes. Optional: ActivityKit Live Activity showing watch battery —
doubles as the iOS 26 background-privilege carrier (docs: CoreBluetooth iOS 26 note).
Watch `IphoneBleManager.kt`: exponential backoff with cap, no continuous scanning
(WeakBridge power model).

## Risks + confidence
- Restore semantics are subtle (advertising must restart correctly post-relaunch)
  — MEDIUM risk, well-documented in Apple "Core Bluetooth Background Processing" guide.
- Free-Apple-ID signing may block some entitlements — flagged already in SETUP;
  verify whether bluetooth background mode works on free provisioning (it should —
  it's not a paid-only entitlement).

## Success metrics
- "Sync gap" incidents (user reports dead link) → near zero over 2 weeks
- Median reconnect time after range-out < 10 s

## DECISION NEEDED
- Ship Live Activity now (extra UX + privileges) or later as part of widget pack?

## Open questions
- Does iOS 27 (out late 2026) add more background measures worth waiting for, or
  is current entitlement set sufficient? Track Apple DMA compliance report updates.
