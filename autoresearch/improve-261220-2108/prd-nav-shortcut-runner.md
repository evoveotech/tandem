# PRD: Turn-by-turn nav card + generalized Shortcut runner

> Auto-generated from research findings. DECISION NEEDED items and LOW-confidence
> sections require your judgment.

## Problem statement
(a) Turn-by-turn haptics on the wrist is a beloved Apple Watch behavior that Apple
deliberately withholds from third parties — Garmin/others work around it by parsing
Maps navigation notifications. (b) The existing canned-reply Shortcuts bridge is
one fixed purpose; users want arbitrary iPhone actions from the watch (smart home,
Focus toggles, music routines).

## User stories
- As a driver/walker, I want "turn left in 200 m" + a buzz pattern on my wrist.
- As a user, I want a watch button that runs any named Shortcut on my iPhone.

## Requirements
**Must**
- Nav card: detect Maps/Google Maps navigation notifications (ANCS appIdentifier +
  message patterns), render dedicated card: direction glyph, distance, street name,
  distinct turn haptic
- Shortcut runner: watch lists user-defined named actions; tap → GATT command →
  iOS app invokes `shortcuts://run-shortcut?name=...`
**Should**
- Direction parser for EN locales + extensible pattern table
- Shortcut actions editable in iOS companion; result/failure surfaced back to watch
**Could**
- ETA/distance summary line; "navigation ended" card
- iOS 26 Bluetooth-connect automation recipes documented in SETUP.md (free win —
  zero code, just docs)
**Won't**
- Map rendering on watch (bandwidth/licensing), real GPS nav of its own
- Background Shortcut execution guarantees beyond what iOS allows

## Acceptance criteria
- During an Apple Maps route, each step change produces a card + haptic within ~2 s
- A configured "Lights off" action fires its Shortcut when tapped on watch
- Non-nav notifications remain unaffected (no false-positive nav cards)

## Technical approach (suggested starting points)
Nav: new `nav/` parser over the ANCS attribute stream (title/message regex + known
Map-app bundle IDs) → `NavCard` composable with arrow glyphs; haptic via
`Vibrator` patterns. Shortcut: generalize `Replier.swift`'s existing GATT→Shortcuts
plumbing into `RunShortcut` action with a name field; watch `ToolsScreen` lists
actions synced from iOS. Honest limit: iOS only launches Shortcuts while the
companion is foreground or via automation triggers — surface that in UI copy.

## Risks + confidence
- Notification-text parsing is inherently flaky (locale, format changes) —
  MEDIUM confidence, version the pattern table.
- Shortcut run from background app — LOW feasibility today without foreground;
  partially mitigated by iOS 26 background-execution improvements; needs testing.
- Nav notifications may stop when phone is locked → falls back to last-known card;
  document limitation.

## Success metrics
- ≥90% of turn steps rendered as cards during a 30-min route
- Zero false-positive nav cards from non-map notifications over a week

## DECISION NEEDED
- Parse ANCS nav notifications, or push nav state via companion reading the same
  notifications? (Companion-side is impossible — iOS apps can't read other apps'
  notifications. ANCS parse on watch is the only path. No real choice.)

## Open questions
- Which nav apps matter to the ICP: Apple Maps, Google Maps, Waze? Pattern table
  order should follow user priority.
