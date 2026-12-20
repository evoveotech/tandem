# Tandem project

Galaxy Watch ↔ iPhone tandem. Structure: `watch/` (Kotlin/Wear OS app),
`ios/Tandem/` (SwiftUI companion), `reference/` (MIT open-source refs, read-only),
`SPEC.md`, `tasks/plan.md`.

## Build

```bash
cd watch && JAVA_HOME=/opt/homebrew/opt/openjdk@17 \
  ANDROID_HOME=$HOME/Library/Android/sdk ./gradlew assembleRelease test
cd ios/Tandem && xcodegen && xcodebuild -project Tandem.xcodeproj \
  -scheme Tandem -destination 'platform=iOS Simulator,name=iPhone 17 Pro Max' build
```

SDK lives at `~/Library/Android/sdk` (platform-tools/adb, android-35, build-tools
35.0.0). AGP requires JDK 17 (`/opt/homebrew/opt/openjdk@17`), not system JDK 21.

## Verify

`./gradlew test` covers ANCS/AMS parsers. BLE behaviour needs physical devices —
report status as COMPILED until user confirms on-device.
