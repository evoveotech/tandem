# PRD: Notification control suite — filters, quiet hours, privacy, history

> Auto-generated from research findings. DECISION NEEDED items and LOW-confidence
> sections require your judgment.

## Problem statement
Tandem mirrors every ANCS notification equally — no per-app muting, no quiet hours,
no content hiding (bank notifications readable on the wrist), no history. Bridge,
WeakBridge, and wear-bridge all ship this suite; its absence is why users describe
raw mirroring as "overwhelming" and get double-buzz fatigue.

## User stories
- As a user, I want to mute noisy apps (or allow only VIPs) so my wrist isn't spam.
- As a user, I want quiet hours/sleep mode so the watch stays silent at night.
- As a user, I want banking/DM content hidden (title only) until I tap.
- As a user, I want to scroll back through notifications I dismissed.

## Requirements
**Must**
- Per-app allow/deny list keyed on ANCS appIdentifier (learn apps on first notif,
  like WeakBridge)
- Quiet hours schedule (daily window) + "while charging" option
- Hide-content mode per app or globally (show app icon + title only)
- On-watch notification history (bounded ring buffer, e.g. 100 items, room/persist)
**Should**
- iOS-side settings UI in companion for the same rules (single source of truth:
  watch owns rules; iOS app edits over GATT)
- Category-level defaults (mute promotions/social by default — opt-in)
- VIP keyword/regex alerts that bypass quiet hours
**Could**
- Per-app vibration patterns + notification reminders (re-buzz undismissed)
- Duplicate suppression (same app+text within N seconds)
**Won't**
- Push any filtering rules to Apple's side (impossible; all filtering is watch-side)

## Acceptance criteria
- Muting WhatsApp stops its haptics/list items; its history entries still recorded
- Quiet hours suppress all non-call buzz; VIP keyword still alerts
- Hide-content shows "WhatsApp — message hidden" until tap
- History survives watch reboot

## Technical approach (suggested starting points)
`ancs/AncsClient.kt` already keys on `NotificationAttributeIDAppIdentifier` — add a
`NotificationPolicy` module evaluated before posting UI/haptic. Store rules in
DataStore; history as bounded SQLite/Proto list. iOS `BleServer.swift`: settings
characteristic read/write over existing `TandemProtocol` GATT. Reference WeakBridge
README for proven filter UX (categories + per-app after first notif).

## Risks + confidence
- Rule-set divergence between watch + iOS settings → pick watch as single owner.
- ANCS appIdentifier ↔ iOS app name mapping for display (already solved via
  `AppIcons.kt` bundled map + `GetAppAttributes`).

## Success metrics
- Zero uninvited buzzes in quiet hours over a week of use
- % users who mute ≥1 app (expect high — validates need)

## DECISION NEEDED
- History retention cap: 24 h / 100 items / configurable?
- iOS 26.3+ EU users get native per-app Notification Forwarding controls — keep
  Tandem's own suite anyway (works worldwide, watch-side)? Recommend yes.

## Open questions
- Should "hide content" require watch unlock/PIN to reveal, or tap-to-reveal?
