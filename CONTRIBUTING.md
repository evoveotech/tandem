# Contributing to Tandem

Thanks for helping make a Wear OS watch work properly with an iPhone.
This document covers how to build, test, and propose changes.

## Ways to contribute

- **Good first issues** — tagged in the issue tracker; small, well-scoped.
- **New features** — check `tasks/plan.md` for the roadmap; open an issue first
  for anything large so we don't duplicate work.
- **Protocol work** — ANCS/AMS parsing edge cases, new GATT characteristics.
- **Docs** — setup steps, feature recipes, screenshots.

## Build

```bash
# Watch app (JDK 17 + Android SDK required)
cd watch && JAVA_HOME=/opt/homebrew/opt/openjdk@17 \
  ANDROID_HOME=$HOME/Library/Android/sdk ./gradlew assembleRelease test

# iOS companion
cd ios/Tandem && xcodegen && xcodebuild -project Tandem.xcodeproj \
  -scheme Tandem -destination 'platform=iOS Simulator,name=iPhone 17 Pro Max' build
```

## Ground rules

- **Tests for protocol code.** Parsers and packet encoders get unit tests —
  they run on the JVM without a device. BLE behavior gets verified on-device;
  say so in the PR.
- **No secrets, ever.** Credentials live in `watch/local.properties`
  (gitignored), never in source.
- **Match the style.** Kotlin follows the existing composable patterns; Swift
  follows the single-responsibility service objects already in the app.
- **Keep the watch's battery sacred.** No always-running animations, no
  fixed-interval retry storms — prefer parked/autoConnect BLE and
  event-driven work. If a feature needs a sensor, say how it sleeps.
- **Document the iOS ceiling.** If a feature relies on a Shortcut or a
  user-facing dialog, say so honestly in the PR — reviewers should never
  have to guess which parts are truly automatic.

## Pull requests

Small, focused, one concern each. Include:

- What it does and why (the "why" matters more than the "what").
- How you tested it — unit tests, simulator, or physical devices (say which).
- Screenshots for UI changes on the watch.

## Code of conduct

Be decent. See [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).
