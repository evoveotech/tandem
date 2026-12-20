# PRD: Focus/DND sync + Tandem Wear OS Tile

> Auto-generated from research findings. DECISION NEEDED items and LOW-confidence
> sections require your judgment.

## Problem statement
Two adjacent gaps: (a) iPhone Focus/DND doesn't suppress watch buzzes — Apple Watch
mirrors Focus automatically; (b) Tandem has no glanceable surface — users must open
the app to see connection state or battery. `INFocusStatusCenter` exposes the Focus
flag; Wear OS `Material3TileService` gives a swipe-left tile.

## User stories
- As a user, I want watch haptics muted when iPhone is in a Focus — mirroring Apple Watch.
- As a user, I want one swipe to see: connected?, phone battery, now playing, ring button.

## Requirements
**Must**
- iOS app reads `INFocusStatusCenter.default.focusStatus.isFocused` (user-authorized)
  and pushes state over GATT on change + on reconnect
- Watch suppresses notification haptics (not the list items) + shows DND glyph while
  Focus active; calls/alarms still alert
- `TandemTileService` (Material3): connection dot, iPhone battery %, ring button,
  now-playing text — reads local state written by `TandemService`
**Should**
- Per-Focus bypass list (calls/VIPs still buzz — ties into notification-controls rules)
- Tile actions: tap ring → FIND_PHONE command; tap battery → details
**Could**
- Sleep Focus → auto-enable watch theater/sleep mode
- Second tile: health snapshot (steps today)
**Won't**
- Set iOS Focus from the watch (Apple exposes no write API — documented one-way limit)

## Acceptance criteria
- Enabling Sleep Focus on iPhone → watch stops buzzing within ~5 s (link permitting)
- Tile renders in <1 s, updates within a few seconds of state change, works offline
  (shows disconnected state rather than spinner)

## Technical approach (suggested starting points)
iOS: `INFocusStatusCenter.requestAuthorization` + Intents extension for change
callbacks (the documented pattern for Focus updates). Push `focus=0/1` through a
new `TandemProtocol` field. Watch: `TandemService` stores to DataStore; notification
pipeline consults it before buzzing (shared with `NotificationPolicy` from the
controls PRD). Tile: `androidx.wear.tiles` `Material3TileService`, data via
DataStore snapshot — no sensor listeners (per the removed-watchface battery lesson).

## Risks + confidence
- Focus change callbacks need an Intents extension target — MEDIUM complexity,
  documented pattern (Gustash/react-native-focus demonstrates structure).
- Tile freshness vs battery — use freshness interval + state pushes, not polling.

## Success metrics
- Zero buzzes during Focus sessions in a test week
- Tile opens render correct state 100% of the time

## DECISION NEEDED
- Suppress haptics only, or hide notifications entirely during Focus? (Recommend:
  haptics only — history should still record.)

## Open questions
- Which Focus modes bypass? Read Focus *type* isn't exposed — only isFocused boolean.
  So bypass lists are global, not per-Focus.
