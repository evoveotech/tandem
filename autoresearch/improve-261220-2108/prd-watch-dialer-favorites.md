# PRD: Watch dialer — ATD outbound calls, recents, Favourites tile

> Auto-generated from research findings. DECISION NEEDED items and LOW-confidence
> sections require your judgment.

## Problem statement
Tandem handles incoming calls but can't place one — Apple Watch users dial from the
wrist constantly. HFP gives bonded hands-free devices `ATD<number>;` (dial),
`AT+BLDN` (last-number redial) through the iPhone's SIM, verified working on
iPhones (~6 s to connect). PBAP (companion PRD) supplies contacts + recents.

## User stories
- As a user, I want to call my partner from the watch without finding my phone.
- As a user, I want a Favourites tile: tap a face → phone dials immediately.
- As a user, I want recent calls (missed/received/placed) browsable on the watch.

## Requirements
**Must**
- `ATD<number>;` dial + `AT+BLDN` redial over existing HFP link
- Phone screen: favorites grid, recents list, free-dial input
- Call-state UI during outbound (dialing/ringing/active via +CIEV events)
- Audio routed to watch speaker/mic (SCO) with "take on phone" escape
**Should**
- Favourites Wear OS tile (pattern: galaxios `FavouritesTileService.kt`)
- Contact photos in dialer where PBAP provides them
**Could**
- Speed-dial numbers configurable from iOS companion
- Voicemail shortcut (ATD to carrier voicemail)
**Won't**
- Call recording, conference management, SIM selection UI

## Acceptance criteria
- Favourite tap → iPhone visibly dialing in ≤ ~6 s
- Outbound call audio works on watch speaker and watch mic
- Recents list matches iPhone recents after PBAP sync
- Call still works when iOS companion app is dead

## Technical approach (suggested starting points)
Extend `calls/` HFP manager: the SLC exists for incoming calls; add ATD/BLDN writes
and +CIEV state handling. `Phonebook.kt`-style PBAP data feeds recents/favorites
(shared with map-pbap PRD — do that PRD first or stub contacts). Reference
`reference/galaxios/.../ui/screens/PhoneScreen.kt` + `FavouritesTileService.kt` for
screen/tile structure. Tile data via local store refreshed by service.

## Risks + confidence
- iOS may present a consent prompt for HF-initiated dialing on some versions —
  MEDIUM; test on iPhone 16 Pro Max.
- ATD while phone is locked — expected to work (car kits rely on it) MEDIUM confidence.
- Emergency numbers: do NOT auto-enable without explicit opt-in (see fall-detection PRD).

## Success metrics
- Dial initiation success ≥95%
- Favorites tile → connected call in < 10 s total

## DECISION NEEDED
- Ship dialer before or together with PBAP? (Recommend: together — recents/favorites
  need phonebook data; ATD-only dial-pad is thin alone.)

## Open questions
- Can one HFP session carry both ANCS-driven incoming call control AND HF-initiated
  ATD cleanly, or do we need separate SLC handling?
