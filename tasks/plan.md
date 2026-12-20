# Plan: Tandem app

## Dependency order

```
SDK setup ──→ scaffold watch app ──→ Slice 1: BLE pair/bond ──→ Slice 2: ANCS
                                  │                            (notifications)
                                  ├─→ Slice 3: AMS media + calls (parallel-ish, same GATT link)
                                  └─→ Slice 4: iOS companion (HealthKit, custom GATT service)
                                       └─→ Slice 5: extras (camera, files, battery)
```

## Slices

- [ ] S0: Android SDK + JDK17 + Gradle installed; reference repos cloned
- [ ] S1: Watch scaffold compiles → installable debug APK (empty Compose screen)
- [ ] S2: BLE scan + bond to iPhone + service discovery finds ANCS
- [ ] S3: ANCS notification pipeline (subscribe Notification Source, fetch attrs via Control Point/Data Source, render list, two-way dismiss)
- [ ] S4: AMS media controls + incoming call UI (accept/reject)
- [ ] S5: iOS companion app: BLE peripheral GATT service + HealthKit write + ring phone
- [ ] S6: Extras: camera shutter, contact sync, watch battery, file browse
- [ ] S7: Package + sideload guide for user verification

## Watch face (Tandem Ultra) — REMOVED

Reverted: watchface module + all complication providers deleted due to battery
drain from sensor listeners / periodic refreshes. History in git if revisited —
any future face must avoid held sensor listeners and frequent `requestUpdate()`.

## Phase 2: Lynio/Bridge parity gap fill (autoresearch/improve-261220-2108)

Dependency order for this session — pure-logic cores first (TDD), wiring after:

```
N1 NotificationPolicy ──┬─→ N3 wire into TandemService ──→ N6 settings UI
N2 NotificationHistory ─┘         │
N4 ANCS action labels ────────────┘ (same files)
N5 Focus sync (iOS→watch) ─→ feeds N1's focusActive
N7 Wear OS Tile (independent — androidx.wear.tiles)
```

Deferred to later phases (big lifts, own sessions): #16 MAP/PBAP, #20 Siri,
#21 dialer (all HFP/BT-classic), #32 internet sharing, #33 multi-watch,
#35 iPhone-side settings channel, #36 reminders push.

Already done and claimed by issues: reconnect backoff (#17 partial),
CBPeripheralManager willRestoreState (#17 partial).

## Risks

- iOS ANCS only works after system-level pairing (bond via Settings or in-app createBond)
- iOS kills background peripherals → health sync may need app foregrounded
- Agent can't test BLE — every slice needs user on-device verification
- Wear OS runtime BT permissions (API 31+) need careful UX
- INFocusStatusCenter requires NSFocusStatusUsageDescription + Intents framework
