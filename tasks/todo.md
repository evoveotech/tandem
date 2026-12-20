# TODO — Phase 2: Lynio parity gap fill

Issue refs: #18 notification controls, #22 ANCS reliability, #24 Focus/DND sync,
#35 iPhone-side watch settings, #36 reminders, #3 watch tile.

## This session (watch-side, TDD where logic is pure)

- [ ] N1 `NotificationPolicy` (pure Kotlin): per-app blocklist, quiet hours
      w/ overnight wrap, VIP keywords, focus-suppression, hide-content set.
      Decides ALERT/SUPPRESS + presentation. → `ancs/NotificationPolicy.kt`
- [ ] N2 `NotificationHistory`: bounded (100) JSON store in SharedPreferences;
      records every ANCS notif regardless of policy → `ancs/NotificationHistory.kt`
- [ ] N3 Wire N1+N2 into `TandemService.postAlert` (policy gate) and the
      notifications flow observer (history record)
- [ ] N4 `PhoneNotification` gains `positiveLabel`/`negativeLabel`; AncsClient
      passes attrs through; AlertsScreen renders labeled action chips →
      `performAction(uid, positive)` — closes #5's action-button half
- [ ] N5 Focus sync: iOS polls `INFocusStatusCenter` → `[0x02, flag]` on status
      char; watch parses in `onTandemStatus` → `policy.focusActive`.
      iOS: add `NSFocusStatusUsageDescription`, import Intents → #24 iOS half
- [ ] N6 Watch notification-settings section (per-app mute, quiet hours,
      VIP keywords) — new `NotifySettingsScreen` or ToolsScreen section
- [ ] N7 `TandemTileService` (androidx.wear.tiles): link state + last alert +
      DND indicator → partial #24, partial #3

## Next sessions

- [ ] #35 iPhone-side settings: settings blob (JSON) over a new GATT char
      or status-char read; iOS ContentView editor; watch applies on connect
- [ ] #36 reminders: iOS EventKit pull → framed push to watch; agenda screen
- [ ] #32 internet sharing: watch HTTP proxy through iPhone socket
- [ ] #33 multi-watch: peripheral handles N centrals; per-device state
- [ ] #16/#20/#21: BT Classic MAP/PBAP + HFP Siri/dialer (port `reference/galaxios/classic/`)

## Verify

- `cd watch && JAVA_HOME=/opt/homebrew/opt/openjdk@17 ANDROID_HOME=$HOME/Library/Android/sdk ./gradlew test assembleDebug` after every slice
- BLE behavior → user on-device check; report COMPILED until confirmed
