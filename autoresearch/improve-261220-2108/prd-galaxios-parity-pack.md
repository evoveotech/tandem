# PRD: Galaxios parity pack — clipboard, calendar, file manager

> Auto-generated from research findings. DECISION NEEDED items and LOW-confidence
> sections require your judgment.

## Problem statement
Galaxios — already vendored in `reference/` — ships a cluster of small continuity
features Tandem lacks: cross-device clipboard, contacts/calendar into watch apps,
camera viewfinder (separate PRD), and file transfer. Individually small, together
they close the "feels like Apple Watch" gap.

## User stories
- As a user, I want to copy a code/address on iPhone and paste it on the watch (or
  vice versa).
- As a user, I want today's calendar on my wrist.
- As a user, I want to pull a photo/screenshot off the watch to my phone.

## Requirements
**Must**
- Clipboard sync: watch ↔ iPhone pasteboard over GATT (text only)
- Calendar: iOS `EventKit` read → today's agenda pushed to watch screen
- File pull: watch file browser → iPhone (screenshots/photos), chunked over GATT
  or Wi-Fi Aware fast path
**Should**
- Push direction too: pick photo on iPhone → appears on watch
- Calendar detail view (event location/notes) on tap
**Could**
- Contact-sync into watch Contacts app via `contacts` provider (galaxios does this)
- Shared file-drop screen on watch
**Won't**
- Full filesystem management, background auto-sync of arbitrary folders

## Acceptance criteria
- Copied text on iPhone pastes on watch within ~2 s
- Watch calendar shows today's events matching iOS Calendar
- A watch screenshot browses/downloads to iPhone Photos

## Technical approach (suggested starting points)
iOS: `UIPasteboard` + `EventKit` + `PhotoLibrary` writes; extend `TandemProtocol`
with clipboard/calendar/file opcodes. Watch: `ClipboardManager` write, calendar
screen (reuse list patterns), file provider listing `/sdcard` subsets. Reference:
`reference/galaxios` WatchBridgeService for the transfer-session shape; Wi-Fi
Aware socket (camera PRD) as the fast path when available.

## Risks + confidence
- iOS pasteboard notifications are limited → sync on-demand/poll-on-connect;
  MEDIUM confidence, document semantics honestly ("syncs when connected/open").
- EventKit permission prompts — standard, low risk.
- File transfer over BLE is slow — set expectations; Wi-Fi Aware upgrades it later.

## Success metrics
- Clipboard round-trip success ≥95%
- Screenshot pull < ~30 s over BLE (Wi-Fi Aware < 2 s when available)

## DECISION NEEDED
- Bundle as one "Continuity" release or three mini-features? Recommend one PRD,
  three independent deliverables behind flags.

## Open questions
- Does Wear OS grant third-party apps clipboard read/write freely on watch?
  (Write yes; read of other apps' clipboards is restricted — only our own writes
  matter, so fine.)
