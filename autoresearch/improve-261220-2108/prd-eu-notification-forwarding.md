# PRD: EU Notification Forwarding (AccessoryNotifications architecture)

> Auto-generated from research findings. DECISION NEEDED items and LOW-confidence
> sections require your judgment.

## Problem statement
In the EU, iOS 26.3+ ships `AccessoryNotifications` + Notification Forwarding:
interactive notifications (replies!), rich content/images, per-app selection, and
Live Activities on third-party wearables — on par with Apple Watch. It's EU-gated
and the framework is thinly documented, but architecting for it now positions
Tandem ahead of every competitor when docs/geo expand.

## User stories
- As an EU user, I want official interactive replies (not ANCS workarounds).
- As an EU user, I want notification images/avatars on my watch.
- As an EU user, I want Live Activities (deliveries, sports, timers) on the watch.

## Requirements
**Must**
- Notification backend abstraction: `NotificationSource` interface with two
  implementations — existing `ANCSSource` and future `ForwardingSource`
- Region detection: EU availability gate + graceful non-EU fallback to ANCS
- Follow Apple's `AccessoryNotifications` framework docs as they land
  (iOS 26.3 SDK surface; verify availability API)
**Should**
- Map forwarded-notification actions to watch action buttons (reply sheet!)
- Per-app forwarding settings surfacing (iOS-side toggle respected, watch shows
  effective set)
**Could**
- Live Activities → watch card stream (iOS 26.5+; dependency on Apple docs)
- Notification images over Wi-Fi Aware fast path
**Won't**
- Attempt to spoof region or bypass Apple's geo-gating — strictly EU-legitimate use

## Acceptance criteria
- Abstraction lands with zero behavior change on ANCS path (regression suite green)
- EU simulator/device (when testable): forwarded notification renders with actions
- Non-EU device: identical behavior to today

## Technical approach (suggested starting points)
Watch-side interface in `ancs/`: extract `NotificationProvider` (already clean —
`AncsClient` + `AncsParser` are pure). New `forwarding/` package behind feature flag.
iOS companion becomes the forwarder: `AccessoryNotifications` framework delivers
notifications to the app → existing GATT channel → watch. Requires iOS app
(companion) unlike ANCS — that's the trade; keep ANCS as always-on fallback.
Track: Apple's DMA compliance reports + AccessoryNotifications framework docs.

## Risks + confidence
- Framework documentation sparse; API may shift — MEDIUM confidence; invest in the
  abstraction now, the implementation when docs stabilize.
- "One accessory at a time" rule — enabling forwarding disables Apple Watch notifs;
  surface this clearly (it's also a feature: no double-buzz!).
- User (owner) is not necessarily in EU — value is strategic (public OSS users).

## Success metrics
- Abstraction merged with zero regressions
- EU-forwarded interactive notification demonstrated end-to-end on device (when
  test hardware/geo available)

## DECISION NEEDED
- Invest now vs wait for Apple docs? Recommend: abstraction layer now (cheap),
  framework integration as a spike when SDK surface is confirmed.

## Open questions
- Is Notification Forwarding geo-locked by region setting, Apple ID, or physical
  location? Affects testing feasibility for the owner.
