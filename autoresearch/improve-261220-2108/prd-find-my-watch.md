# PRD: Find My Watch — reverse ring + proximity radar

> Auto-generated from research findings. DECISION NEEDED items and LOW-confidence
> sections require your judgment.

## Problem statement
Tandem rings the phone from the watch but not the reverse — yet "find each other
both ways" is table stakes in every competitor (Bridge, COROS, Omni). The
infrastructure is nearly free: the watch already holds a GATT link; the iOS app
already speaks TandemProtocol.

## User stories
- As a user, I want to ring my watch from the iPhone when it's under a cushion.
- As a user, I want a hot/cold signal meter when the watch might be in another room.

## Requirements
**Must**
- `FIND_WATCH` command over existing GATT service → watch plays loud alert + flash
- Alert stops from watch button press or iOS "found it" command
**Should**
- RSSI proximity view in iOS app (warmer/colder gauge while connected or scanning)
- Alarm overrides watch silent mode (it's a find feature, not a notification)
**Could**
- "Left behind" hint: iOS notification when link drops for > N minutes during day
- Watch-side "ring phone" gets matching RSSI meter (symmetry)
**Won't**
- UWB precision finding (watch has no UWB), crowdsourced Find My network (Apple-only)

## Acceptance criteria
- "Find Watch" in iOS app → audible+visible alert on watch within ~2 s of command
- RSSI meter changes monotonically-ish walking toward the watch
- Works when watch screen is off / app backgrounded (service owns it)

## Technical approach (suggested starting points)
`service/TandemService.kt`: handle new `FIND_WATCH` opcode from `TandemProtocol`
(already has ring-phone direction — mirror it). Alert: play alarm via watch
`MediaPlayer`/`AudioManager` + screen wake. iOS `RingAndCamera.swift`: add
inverse command + `CBCentral` RSSI polling (`readRSSI` timer while connected;
advertising RSSI when disconnected if watch advertises).

## Risks + confidence
- Watch speaker volume vs cushions — can't fix hardware; screen flash helps.
- Disconnected state: only last-known-BLE-position hint possible — set expectation
  honestly ("if it has power and is in range").
- LOW risk overall — small, well-bounded feature.

## Success metrics
- Alert audible in another room (user-verified)
- RSSI meter resolves "which room" reliably

## DECISION NEEDED
- Alert sound: fixed siren vs user-selectable tone?

## Open questions
- Should the watch auto-alert on disconnection too (anti-loss: forgot watch at gym)?
  Conflicts with everyday range-outs; recommend opt-in only.
