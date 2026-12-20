# PRD: Bluetooth Classic MAP + PBAP — real replies, contacts, call log

> Auto-generated from research findings. DECISION NEEDED items and LOW-confidence
> sections require your judgment.

## Problem statement
iPhone notifications on Tandem are read-only via ANCS; "replies" today go through a
watch → GATT → iOS Shortcuts hack that needs the companion app and only sends canned
strings. Meanwhile iOS exposes Message Access Profile (MAP) and Phone Book Access
Profile (PBAP) to bonded devices like car kits — enabling true iMessage/SMS replies
and contact/recent-call sync with no companion app in the loop.

## User stories
- As a watch user, I want to reply to a text from my wrist (voice, keyboard, canned)
  so I never pull out my iPhone.
- As a watch user, I want my iPhone contacts and recent calls on the watch so I can
  call people back without the iOS app installed.
- As an owner sideloading, I want replies that work even when the companion app was
  killed/expired.

## Requirements
**Must**
- Bluetooth Classic RFCOMM link alongside BLE (OBEX session layer)
- MAP client: send message via iPhone (push-message), list/handle message events
- PBAP client: pull phonebook (vCard) + call-history folders; store encrypted on watch
- Reply UI: canned list, T9/speech input, per-conversation threading
- Graceful dual-path: MAP reply when Classic link up; Shortcuts path as fallback
**Should**
- Favorites selection synced to watch; vCard photo decode where available
- iOS Bluetooth settings toggle documentation ("Show notifications" + MAP/PBAP perms)
**Could**
- MMS/group handling, message mark-read
**Won't**
- Replace the GATT channel for health/media commands

## Acceptance criteria
- Reply typed on watch arrives to recipient as normal iMessage/SMS within ~5 s
- Contact list ≥500 entries browsable on watch; recents list shows ANCS-consistent data
- Works with iOS companion app fully closed/expired
- `./gradlew test` covers OBEX session + vCard parse edge cases

## Technical approach (suggested starting points)
Port/adapt `reference/galaxios/app/src/main/java/com/watchbridge/classic/`
(`Obex.kt`, `MessageSender.kt`, `Phonebook.kt`, `VCard.kt`, `ClassicLink.kt`) into
`watch/.../classic/` — MIT-licensed, keep attribution. Wear OS exposes
`BluetoothAdapter`/`BluetoothSocket` for RFCOMM; iPhone must have the watch bonded
as a hands-free device (already true for HFP). New `ui/screens/ReplyScreen.kt` paths
route to `MessageSender` when Classic link is up.

## Risks + confidence
- iOS may gate MAP behind a per-device Bluetooth permission toggle (like cars need)
  — HIGH confidence it exists, LOW on exact UX friction; document in SETUP.md.
- Classic + BLE coexistence power cost — MEDIUM; connect Classic on-demand only
  (galaxios does exactly this: connect for Phone/send then drop).

## Success metrics
- Reply succeeds ≥95% of attempts with Classic link warm
- Contact sync of 500 contacts < 60 s first time, < 5 s incremental

## DECISION NEEDED
- Keep Shortcuts reply path as fallback, or hard-cut to MAP? (Recommend: keep both,
  prefer MAP.)
- Voice input on watch: Samsung keyboard dictation vs on-device STT?

## Open questions
- Does iOS 26.x still expose MAP/PBAP to freshly-bonded accessories, or did Apple
  restrict post-DMA? Verify on iPhone 16 Pro Max first.
