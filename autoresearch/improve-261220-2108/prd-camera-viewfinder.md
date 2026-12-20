# PRD: Camera viewfinder + burst/countdown modes

> Auto-generated from research findings. DECISION NEEDED items and LOW-confidence
> sections require your judgment.

## Problem statement
Current shutter is blind — no preview. Bridge ships countdown/burst/hold-to-shoot;
galaxios shows a live viewfinder. BLE can't stream frames; iOS 26's Wi-Fi Aware
framework + Android's `WifiAwareManager` implement the same cross-platform NAN
standard — a real encrypted p2p socket between watch and iPhone.

## User stories
- As a user, I want to see the iPhone's framing on my wrist before shooting.
- As a user, I want countdown, burst, and hold-to-shoot from the watch.
- As a user, I want to flip front/back camera and tap-to-set-focus from the watch.

## Requirements
**Must**
- Wi-Fi Aware session: pairing flow → encrypted NAN socket watch↔iPhone
- Live preview: low-res HEVC/JPEG frames (start ~320px, ~5-8 fps) streamed to watch
- Capture actions: single, countdown (3/5/10s), burst, hold-to-shoot; saved to Photos
**Should**
- Camera switch (front/back), flash toggle, zoom steps
- Graceful fallback: shutter-only over BLE when Wi-Fi Aware unavailable
**Could**
- Video start/stop with elapsed timer on watch
- Watch-stored last-shot thumbnail
**Won't**
- Full-resolution preview (bandwidth/latency not worth it), ProRAW controls

## Acceptance criteria
- Preview latency < ~300 ms glass-to-glass on same desk
- All capture modes land in iOS Photos correctly
- BLE-only mode still fires the shutter (no regression)

## Technical approach (suggested starting points)
iOS 26 `WiFiAware` framework + entitlements; watch side `WifiAwareManager`
(API 26+, Wear OS supports it — verify on Watch 5 Pro). Pair once via
`WAPairedDevice` + Android `WifiAwareManager` attach; then `NetworkConnection`/
`Socket` for frames. iOS captures via `AVCaptureSession` → compress → socket;
watch decodes JPEG in `MediaScreen`. Reference: Meta's wearables DAT uses Wi-Fi
Aware exactly this way for glasses streams. Camera modes extend
`RingAndCamera.swift` commands.

## Risks + confidence
- Wi-Fi Aware on Wear OS hardware support varies — MEDIUM; verify Watch 5 Pro has
  NAN capability before committing (fallback = keep shutter-only).
- iOS 26-only → users on older iOS keep old behavior; feature-flag.
- Preview frame rate may need tuning; start low.

## Success metrics
- Viewfinder usable for group-shot framing (subjectively verified)
- Capture success ≥98%; no BLE link instability during stream

## DECISION NEEDED
- JPEG vs HEVC for preview frames? (JPEG simpler; HEVC better latency but needs
  decode pipeline on watch — recommend JPEG first.)

## Open questions
- Does the Watch 5 Pro's Wi-Fi chipset expose NAN? (Hardware gate — check specs/
  run `WifiAwareManager.isAvailable` early.)
