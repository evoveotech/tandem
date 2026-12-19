# Bridge — Setup Guide

Galaxy Watch ↔ iPhone bridge: ANCS notifications + calls, AMS media control,
custom BLE channel for health/commands. Wear OS 4+ watch, iOS 16+ phone.

## 1. Install the watch app (one-time)

On the **watch**: Settings → Developer options → enable **ADB debugging** and
**Debug over Wi-Fi**. Note the IP shown.

```bash
export ANDROID_HOME=$HOME/Library/Android/sdk
$ANDROID_HOME/platform-tools/adb connect <watch-ip>:5555
$ANDROID_HOME/platform-tools/adb -s <watch-ip>:5555 install -r \
  watch/app/build/outputs/apk/debug/app-debug.apk
```

## 2. Pair to the iPhone

1. Open **Bridge** on the watch, grant Bluetooth + notification permissions.
2. Tap **Pair iPhone**, select your phone in the list (Apple devices sort first).
3. The iPhone shows a Bluetooth pairing dialog → tap **Pair**.
4. Watch shows **Connected**. From now on iOS notifications, calls, and media
   controls flow automatically — even with the iOS app not installed.

## 3. Install the iOS companion app (health, ring, camera)

Open `ios/Bridge/Bridge.xcodeproj` in Xcode → Signing → pick your Apple ID team →
run on your iPhone. Free Apple ID works (re-sign every 7 days, or use SideStore);
a $99/yr developer account signs for a year.

## 4. Remove the Bridge Ultra watch face (battery drain)

The face and its complication providers were removed because they drained the
battery. To clear it off the watch:

```bash
# switch to a Samsung face first: long-press current face → pick a stock face
$ANDROID_HOME/platform-tools/adb -s <watch-ip>:5555 uninstall com.evoveo.bridge.watchface
$ANDROID_HOME/platform-tools/adb -s <watch-ip>:5555 install -r \
  watch/app/build/outputs/apk/debug/app-debug.apk   # providers removed from the app too
```

## Rebuild

```bash
cd watch && JAVA_HOME=/opt/homebrew/opt/openjdk@17 \
  ANDROID_HOME=$HOME/Library/Android/sdk ./gradlew assembleDebug
cd ios/Bridge && xcodegen && xcodebuild -project Bridge.xcodeproj \
  -scheme Bridge -destination 'platform=iOS Simulator,name=iPhone 17 Pro Max' build
```
