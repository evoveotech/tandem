# PRD: iOS widget pack + weather push to watch

> Auto-generated from research findings. DECISION NEEDED items and LOW-confidence
> sections require your judgment.

## Problem statement
Two low-cost polish items competitors ship: Bridge puts watch battery on Lock
Screen/Dynamic Island via Live Activity; openwrist pushes weather+config down to
the watch. Tandem reads watch battery but shows it nowhere on iPhone, and the watch
has no weather because Samsung's weather app needs the Android companion.

## User stories
- As a user, I want to glance at my Lock Screen and see watch battery + connection.
- As a user, I want current weather + forecast on the watch (a tile/screen).

## Requirements
**Must**
- WidgetKit small widget + ActivityKit Live Activity: watch battery %, charging
  state, connection status (updated on GATT battery reads + link events)
- iOS fetches weather (Apple WeatherKit or Open-Meteo free tier), pushes current +
  hourly to watch over GATT; watch renders weather screen
**Should**
- Live Activity doubles as iOS 26 background-privilege holder (see bg-exec PRD —
  synergy, not accident)
- Weather push cadence: on demand + every ~30-60 min while connected
**Could**
- Watch weather tile (second tile slot)
- Severe-weather alert push as special notification card
**Won't**
- Radar/maps imagery, paid weather APIs

## Acceptance criteria
- Lock Screen widget shows live watch battery within ~1 min of change
- Watch weather screen shows current conditions + next 12 h, auto-refreshed
- Works with zero extra watch permissions (data comes down the existing link)

## Technical approach (suggested starting points)
iOS: WidgetKit extension target + ActivityKit; `BleServer` already tracks battery —
publish to shared App Group UserDefaults for the widget. Weather: `WeatherKit`
(needs paid dev account) vs Open-Meteo (free, no key) — DECISION below; serialize
compact forecast into `TandemProtocol` push. Watch: `WeatherScreen` + DataStore;
tile per focus-sync PRD tile service (same `Material3TileService` pattern, second
tile entry).

## Risks + confidence
- WeatherKit requires paid Apple Developer account — DECISION NEEDED; Open-Meteo is
  the zero-cost path and fine for a wrist summary.
- Live Activity entitlement on free signing — verify (ActivityKit generally works
  on free provisioning; earlier noop-project note said Live Activities "may" fail —
  test).

## Success metrics
- Battery widget staleness < 2 min while connected
- Weather accuracy matches iPhone weather app within a degree

## DECISION NEEDED
- WeatherKit (paid account) vs Open-Meteo (free, no account)? Recommend Open-Meteo
  to keep the zero-cost project ethos.

## Open questions
- Watch-side weather icons: bundle Material weather icons vs fetch from companion?
  (Recommend bundled — zero latency.)
