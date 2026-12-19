# Plan: Bridge app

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

## Watch face slices (Bridge Ultra / Modular Ultra)

- [x] WF1: `watchface.xml` — elevation bezel, date disc, badge slot, top slots, digital
      time, forecast strip slot, bottom-row slots, elevation slot. `assembleDebug` green.
- [x] WF2: `complication/WeatherComplicationService` — Open-Meteo fetch, cache,
      forecast-strip bitmap renderer. JVM tests for hour selection + code→icon map.
- [x] WF3: `complication/` rings (Health Services daily), compass (rotation vector),
      elevation (GPS/barometer) providers. JVM tests for cardinal/altitude/ring math.
- [x] WF4: Manifest wiring, `watchface-complications-data-source` dep, full build+test.

## Risks

- iOS ANCS only works after system-level pairing (bond via Settings or in-app createBond)
- iOS kills background peripherals → health sync may need app foregrounded
- Agent can't test BLE — every slice needs user on-device verification
- Wear OS runtime BT permissions (API 31+) need careful UX
