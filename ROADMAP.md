# Roadmap

## 0.1.0 — Advanced Interlocking
- [x] NeoForge 1.21.1 / Java 21 project foundation.
- [x] Atomic route reservation core.
- [x] Conflict and occupied-section checks.
- [x] Unit tests for reservation safety.
- [ ] Connect route definitions to Create railway graph edges.
- [ ] Read train occupancy from Loconautics/Sable integration.
- [ ] Add persistent interlocking controller block.
- [ ] Add route setup and status screen.
- [ ] Add in-world route status feedback.

## 0.2.0 — Signal and switch control
- [ ] Route-controlled signal aspects.
- [ ] Lock switches while a route is reserved.
- [ ] Release routes after train clearance.
- [ ] Fail-safe red state on missing or stale data.

## 0.3.0 — Dispatch
- [ ] Network overview and dispatcher panel.
- [ ] Route request queue and priorities.
- [ ] Optional CC: Tweaked peripheral integration.

## Safety rules
- Unknown, conflicting or stale state must never grant a route.
- Keep server authoritative; clients only display synchronized state.
- Integrate through narrow adapters rather than duplicating Loconautics internals.
