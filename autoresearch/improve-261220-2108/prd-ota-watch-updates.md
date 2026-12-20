# PRD: OTA watch-app updates via companion

> Auto-generated from research findings. DECISION NEEDED items and LOW-confidence
> sections require your judgment.

## Problem statement
Every Tandem release currently demands the adb ritual: enable Wi-Fi ADB on the
watch, connect, `adb install -r`. For a sideloaded personal project that friction
means stale builds stay on the wrist. The iOS companion can download the APK and
push it over Wi-Fi Aware (or BLE fallback), then trigger a package-install session
on the watch — openwrist already ships exactly this pattern.

## User stories
- As the owner, I want new builds to reach the watch without a computer.
- As a user, I want update progress + a clear "restart app" cue on the watch.

## Requirements
**Must**
- iOS: fetch APK (from GitHub Releases / local build share), transfer to watch
  (Wi-Fi Aware fast path, BLE chunked fallback)
- Watch: receive to cache, verify hash, launch `PackageInstaller` session →
  user confirms system install prompt → app restarts
- Version negotiation: companion knows watch build; offer update only when newer
**Should**
- Delta/signature check (SHA-256) + resume on interrupted transfer
- "Update available" card on watch home screen
**Could**
- Changelog screen before install
- Watch→iPhone direction for companion IPAs (probably not — App Store/sideload
  flow differs; skip)
**Won't**
- Silent/background install (Wear OS requires user confirm — by design)

## Acceptance criteria
- Companion → watch APK install completes end-to-end with one user tap on watch
- Corrupted/partial transfer detected via hash, never installs
- Update flow works on same Wi-Fi without internet after download completes

## Technical approach (suggested starting points)
Transport: reuse Wi-Fi Aware socket from camera-viewfinder PRD; fallback chunked
GATT writes (slow — cap expectations ~MB/min). Watch: `PackageInstaller` API
(`PackageInstaller.Session` commit → system confirmation UI). Version source:
`BuildConfig` advertised over GATT; companion compares. Release source: DECISION
— GitHub Releases vs manual share sheet.

## Risks + confidence
- Wear OS may restrict `PackageInstaller` for non-store apps — MEDIUM; adb install
  works so sideload path exists; the session API needs on-device verification.
- BLE fallback transfer times for multi-MB APKs — patience UX needed.

## Success metrics
- Update cycle time (release → installed) < 5 min end-to-end on Wi-Fi Aware
- Zero bricked installs (hash verification catches all corruption)

## DECISION NEEDED
- APK source of truth: GitHub Releases (needs repo public/token) vs Xcode-adjacent
  build-share flow vs local HTTP drop? Recommend GitHub Releases — the repo is
  already on GitHub.

## Open questions
- Is `REQUEST_INSTALL_PACKAGES` honored on Wear OS for sideloaded apps, or does the
  watch force adb? Verify on-device before building the transfer pipeline.
