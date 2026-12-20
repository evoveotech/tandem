# PRD: Deep health sync — sleep stages, SpO2, HRV, GPS routes, auto-sync

> Auto-generated from research findings. DECISION NEEDED items and LOW-confidence
> sections require your judgment.

## Problem statement
Current sync covers steps/heart-rate/basic sleep via passive listener. Competitors
gate automatic sync, sleep stages, and GPS workout routes behind premium; Merge is
notorious for missing/inconsistent data. HealthKit accepts all of these for free —
the gap is collection depth on the watch and sync reliability, not Apple limits.

## User stories
- As a health-tracking user, I want full sleep stages (awake/light/deep/REM) in
  Apple Health, like Apple Watch gives.
- As a runner, I want my watch-recorded GPS route attached to the workout in Apple
  Health.
- As a user, I want HRV/SpO2/resting-HR trends without paying a subscription.
- As a user, I want sync to just happen — no manual "sync now" ritual.

## Requirements
**Must**
- Sleep-stage session write (HKCategoryType sleepAnalysis: inBed/light/deep/REM/awake)
- Workout + route: HKWorkoutBuilder + HKWorkoutRouteBuilder with GPS samples from watch
- SpO2, respiratory rate, resting HR quantity writes
- Automatic scheduled sync (background BLE window + Wi-Fi Aware fast path when avail)
**Should**
- Samsung Health Sensor SDK (dev-mode) raw metrics on watch for HRV/SpO2 depth
  (OpenFit proves this path on Wear OS 6) — better than Health Services passive only
- HRV via heartbeat-series write (HealthKit derives SDNN)
- Conflict policy: Apple-Health-preferred dedup (skip ranges already present)
**Could**
- Body composition (Watch 5 Pro BIA) → body mass/BMI writes
- Historical backfill of watch-buffered data
**Won't**
- Fake ECG (not writable); Samsung Health app data (separate store, no export API)

## Acceptance criteria
- A night's sleep appears staged in Apple Health morning-of without opening app
- Recorded workout shows map route + HR zones in Apple Health
- HRV/SpO2 samples visible in Apple Health "Browse"
- Sync deduplicates: re-running sync never doubles samples

## Technical approach (suggested starting points)
Watch `health/`: extend `HealthRecorder`/`MovaSync` packets with stage/route/spo2
payloads (HealthPacket already exists — extend schema with versioned types).
iOS `HealthStore.swift`: add the new HK writes; use `HKWorkoutRouteBuilder` +
`CLLocation` batch. Transport: existing GATT channel, chunked; upgrade to Wi-Fi
Aware socket when PRD-camera lands (same infra). Consider Sensor SDK for raw PPG.

## Risks + confidence
- Samsung Health Sensor SDK requires dev-mode enablement — setup friction; MEDIUM.
- Background sync depends on PRD-ios-background-execution — order accordingly.
- Free-Apple-ID HealthKit entitlement caveat — HIGH risk on sideloaded builds;
  document that Xcode-signed personal builds get it, AltStore free may not.

## Success metrics
- Sleep-stage coverage ≥95% of nights synced by 9am
- Route completeness: ≥98% of recorded GPS points land in Apple Health

## DECISION NEEDED
- Sensor SDK (deeper data, dev-mode toggle needed) vs Health Services only
  (zero setup, shallower)? Recommend Sensor SDK behind a feature flag.
- Auto-sync cadence: hourly, on-charge, on-demand? Battery tradeoff.

## Open questions
- Does the watch's own sleep tracking produce stage data readable by a third-party
  app, or must we compute stages from raw HR/movement (like Bridge's on-device ML)?
