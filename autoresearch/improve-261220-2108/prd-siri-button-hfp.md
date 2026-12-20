# PRD: Siri button — HFP voice recognition on the watch

> Auto-generated from research findings. DECISION NEEDED items and LOW-confidence
> sections require your judgment.

## Problem statement
Every "Galaxy Watch + iPhone" user loses Siri — the most-lamented Apple Watch gap
after replies. Apple's own Accessory Design Guidelines document Siri over HFP for
non-MFi accessories: `AT+XAPL` identification, `AT+APLSIRI?` for availability, and
`AT+BVRA` to open a Siri session with a SCO audio link — all over the hands-free
connection Tandem already maintains.

## User stories
- As a user, I want to hold a button on the watch and talk to Siri through the
  watch mic/speaker — timers, texts, "call Mom".
- As a user, I want the watch to show me if Siri is unavailable (disabled/Focus).

## Requirements
**Must**
- `AT+XAPL` accessory-identification handshake after HFP Service Level Connection
- `AT+APLSIRI?` status query; show enabled/disabled/unavailable states
- `AT+BVRA=1` trigger → SCO audio to watch mic/speaker; `+BVRA: 0` end-state UI
- Watch UI: Siri button + session state (listening/thinking)
**Should**
- Long-press remappable (Siri vs voice-memo vs nothing)
- Latency tuning: wake link out of sniff before BVRA (~500 ms saved per Google's
  BVRA latency notes)
**Could**
- Read results back? (No — Siri audio is the contract; no transcript available.)
**Won't**
- On-watch voice assistant or cloud STT — this is a Siri pass-through only

## Acceptance criteria
- Long-press → Siri audibly responds via watch speaker within ~2 s
- Follow-up commands work for the session's duration; clean teardown
- No disruption to ANCS/AMS on the BLE link during a session

## Technical approach (suggested starting points)
`calls/` package owns HFP today (answer/decline). Add `SiriSession` state machine
reusing the existing RFCOMM channel for HFP AT commands — check whether current
HFP impl already does SLC + AT plumbing or relies on Android's handsfree stack.
If Android `BluetoothHeadsetClient`/hands-free-client APIs are used, verify
`sendVendorSpecificCommand`/`BluetoothHeadsetClient#sendVendorSpecificResultCode`
can emit raw AT (BVRA is standard enough that some stacks expose voice-recognition
APIs directly). Fallback: own RFCOMM HFP-client like galaxios classic link.
Sources: Apple Accessory Design Guidelines §46; HFP 1.9 §4.25.

## Risks + confidence
- Wear OS may abstract HFP control away — Android's `BluetoothHeadsetClient` has
  vendor-command support, so MEDIUM risk only.
- SCO audio routing to watch speaker on Wear OS — MEDIUM; Watch 5 Pro has speaker.
- iOS may ignore BVRA from unidentified accessories → `AT+XAPL` first (per spec).

## Success metrics
- Siri activation success ≥90% of button presses when HFP link healthy
- Activation-to-audio latency < 2 s median

## DECISION NEEDED
- Which physical interaction: dedicated Settings gesture, long-press home, or
  in-app button? (Watch 5 Pro has 2 buttons; home is usually remappable.)

## Open questions
- Does Wear OS's Bluetooth stack expose raw HFP vendor commands without a custom
  RFCOMM implementation? Answer this first — it decides port vs reuse.
