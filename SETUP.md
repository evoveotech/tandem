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
  watch/app/build/outputs/apk/release/app-release.apk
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

## 4. Calls on the watch speaker (one-time toggle)

The watch already pairs to the iPhone over classic Bluetooth — enabling the
phone-audio profile routes call audio to the watch speaker/mic:

1. On the **watch**: Settings → Connections → **Bluetooth**.
2. Tap your iPhone in the paired list → enable **Calls** (phone call audio).
3. Answer a call from the watch's incoming-call screen → audio plays on the
   watch speaker, mic picks up your voice.

Battery note: keeping the classic-BT call link costs some power — turn the
toggle off if you don't use watch calls.

## 5. Reply to SMS / WhatsApp from the watch

iOS has no silent send-message API, so replies go through two Shortcuts you
install once. The Shortcuts app flashes briefly on the iPhone when a reply
sends.

**"BridgeSMS" shortcut** (iMessage/SMS):
1. Shortcuts app → **+** → name it **BridgeSMS**.
2. Add action **Split Text** — input: *Shortcut Input*, separator: `|` (custom).
3. Add action **Send Message** — message: *item 2* of Split result,
   recipients: *item 1*.

**"BridgeWhatsApp" shortcut** (WhatsApp):
1. Same as above, named **BridgeWhatsApp**.
2. Instead of Send Message, use **Send Message via WhatsApp** — message:
   *item 2*, recipient: *item 1* (WhatsApp resolves the contact name).

Then on the watch: open a notification in Bridge → tap **Reply** → pick a
canned reply. The iOS app resolves the sender's name to a number via Contacts
(grant Contacts permission on first launch) and fires the matching shortcut.
Works best when the iPhone is unlocked; a locked phone may delay the send
until next unlock.

## 6. Remove the Bridge Ultra watch face (battery drain)

The face and its complication providers were removed because they drained the
battery. To clear it off the watch:

```bash
# switch to a Samsung face first: long-press current face → pick a stock face
$ANDROID_HOME/platform-tools/adb -s <watch-ip>:5555 uninstall com.evoveo.bridge.watchface
$ANDROID_HOME/platform-tools/adb -s <watch-ip>:5555 install -r \
  watch/app/build/outputs/apk/release/app-release.apk   # providers removed from the app too
```

## Rebuild

```bash
cd watch && JAVA_HOME=/opt/homebrew/opt/openjdk@17 \
  ANDROID_HOME=$HOME/Library/Android/sdk ./gradlew assembleRelease
cd ios/Bridge && xcodegen && xcodebuild -project Bridge.xcodeproj \
  -scheme Bridge -destination 'platform=iOS Simulator,name=iPhone 17 Pro Max' build
```
