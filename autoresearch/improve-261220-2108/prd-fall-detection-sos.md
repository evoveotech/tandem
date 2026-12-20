# PRD: Fall detection → SOS emergency dial

> Auto-generated from research findings. DECISION NEEDED items and LOW-confidence
> sections require your judgment.

## Problem statement
Samsung's fall detection and SOS require Galaxy Wearable — an Android-only app —
so Galaxy Watch + iPhone users have zero safety net, while Apple Watch fall
detection is a headline feature. Tandem can fill this: watch accelerometer →
fall heuristic → countdown UI → `ATD` to an emergency number over the existing
HFP link.

## User stories
- As a user (or family member of one), I want the watch to notice a hard fall and
  call my emergency contact if I don't respond.
- As a user, I want a clear countdown to cancel false alarms before any call goes
  out.

## Requirements
**Must**
- Fall heuristic: accelerometer (Health Services/SensorManager) impact + stillness
  pattern → alert card, LOUD alarm + vibration, 30-60 s countdown
- Cancel path (big tap target); on timeout → `ATD<emergency-number>;` via HFP
- Emergency contact config synced from iOS companion (uses PBAP contacts from the
  dialer PRD)
- False-positive tuning: sensitivity setting, "I'm OK" friction intentionally low
**Should**
- Also notify companion app (critical alert on iPhone) alongside the call
- Post-fall UI: "SOS placed at HH:MM" state
**Could**
- Manual SOS gesture (5× home-button press) → same countdown → call
- Location in post-call companion alert (watch has GPS)
**Won't**
- Auto-call 911 silently — always countdown + cancel; medical advice or monitoring
  claims; messaging-only SOS (calls via HFP are the reliable primitive)

## Acceptance criteria
- Simulated fall (dropped watch test) triggers countdown; cancel stops it reliably
- Countdown expiry places a real call to the configured number via ATD
- Zero false-call incidents in a week of normal wear (tune sensitivity to achieve)

## Technical approach (suggested starting points)
Watch `health/` or new `safety/` module: accelerometer batch via Health Services
`PassiveMonitoringClient` or SensorManager; state machine armed → impact →
stillness → countdown → dial. Dial reuses HFP ATD plumbing from the dialer PRD.
UI: full-screen countdown composable + alarm tone. Companion: emergency contact
picker writing to watch config GATT.

## Risks + confidence
- False positives = real-world harm (spurious emergency calls) — this is the
  riskiest feature in the plan; MEDIUM confidence overall. Tune conservatively;
  default sensitivity LOW; ship behind opt-in toggle with clear disclaimers.
- Watch worn loosely/in bed → more noise; consider "only when wearing" gate via
  off-wrist detection.
- ATD to emergency services during no-coverage or roaming — real caveat; document.

## Success metrics
- 0 spurious emergency calls per user-month (the only metric that matters)
- Test-drop detection rate ≥80% at default sensitivity

## DECISION NEEDED
- Default emergency target: user-configured contact only, or allow 911/112 with a
  scary-confirmed opt-in? (Recommend: contact by default; 911 behind explicit toggle
  + legal disclaimer.)
- Ship at all before on-device validation? Recommend: build, mark experimental,
  require explicit user enable.

## Open questions
- Does watch hardware allow always-on accelerometer at usable rates without the
  battery hit that killed the watch face? Duty-cycle design needed.
