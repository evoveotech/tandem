# PRD: ANCS reliability hardening pack

> Auto-generated from research findings. DECISION NEEDED items and LOW-confidence
> sections require your judgment.

## Problem statement
Cross-platform ANCS implementations hit documented iOS traps: subscribe to Service
Changed then rediscover without an indication → iOS disconnects every ~30 s;
parallel attribute requests corrupt streams; unbounded resubscribe loops drain
battery. These are *known* failure modes with known fixes — cheap, JVM-testable,
and they eliminate the "notifications randomly die" complaint class entirely.

## User stories
- As a user, I want the link to stay up for days, not silently drop after toggling
  Bluetooth.
- As a user, I want notifications to resume correctly after the watch reboots.

## Requirements
**Must**
- Service-Changed-gated rediscovery: cache GATT services after first discovery;
  only rediscover on Service Changed indication or new bond
- Serialize attribute requests (one `Get Notification Attributes` in flight)
- Bounded recovery: ≤3 resubscribe attempts per connection, then idle until next
  connection — never tight-loop
- Epoch/UID discipline: attribute fragments from a stale subscription discarded
**Should**
- Connection-health surface: expose ANCS/AMS/GATT sub-state on watch settings
  screen (like WeakBridge's separate notification/music status)
- Watch-side metrics: disconnect reasons logged + viewable (0x13 storm detector)
**Could**
- Proactive ANCS availability polling after Service Changed debounce
- Keep-alive-free idle: rely on bond + iOS-side reconnect, zero scan traffic
**Won't**
- Work around genuinely missing ANCS (pre-permission state) — only retry sanely

## Acceptance criteria
- BT off → on restores notifications without manual intervention, no 30 s drops
- Watch reboot → full ANCS resume in < 15 s after reconnect
- 7-day soak: zero unrecovered disconnects
- Unit tests cover: Service-Changed gate, single-in-flight serializer, epoch drop

## Technical approach (suggested starting points)
`ancs/AncsClient.kt` + `ble/IphoneBleManager.kt`: add `GattCache` (persisted service
UUID set per bond), subscribe Service Changed before first discovery, gate
`discoverServices` on indication/fresh-bond. `AttributeAssembler` already
reassembles fragments — add sequence/UID validation + in-flight mutex. ersa.dev
"Apple connectivity" wiki is the reference model (queues, epochs, bounded retries).
`./gradlew test` covers all of it — pure JVM.

## Risks + confidence
- Cache invalidation edge cases after iOS updates — MEDIUM; Service Changed covers it.
- This is the highest-confidence fix set in the whole plan — documented failure
  modes with documented cures, all unit-testable.

## Success metrics
- Zero 0x13/30 s disconnect storms in logs over soak week
- Notification arrival latency p95 stays < 2 s post-reconnect

## DECISION NEEDED
- None blocking — do this early; every other BLE feature inherits the stability.

## Open questions
- Does current code already cache services / handle Service Changed? Audit first —
  may already be partially done.
