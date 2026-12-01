# Roadmap

## 0.1.0 — Advanced Interlocking
- [x] NeoForge 1.21.1 / Java 21 project foundation.
- [x] Atomic route reservation core.
- [x] Symmetric conflict and occupied-section checks.
- [x] Atomic full-world train occupancy snapshots.
- [x] Fail-closed route requests when occupancy snapshots are stale.
- [x] Server tick integration with Loconautics' Sable train registry.
- [x] Track-edge section IDs from Create graph endpoint locations.
- [x] Isolated JUnit tests for the Java-only safety core.
- [x] Read Create railway graph nodes, unique track edges, and signal boundaries through a fail-closed adapter.
- [x] Find deterministic candidate paths between selected signal sides.
- [x] Discover deterministic entry-to-exit candidate paths from selected Create signal sides.
- [x] Derive alternative branch sections for every traversed junction as switch-lock candidates.
- [x] Discover an in-memory route catalog for reachable signal-side pairs.
- [x] Derive symmetric route conflicts for incompatible traversals of the same junction.
- [ ] Persist route definitions and reserve graph paths between selected entry and exit signals.
- [ ] Add persistent interlocking controller block.
- [ ] Add route setup and status screen.
- [ ] Add in-world route status feedback.

## 0.2.0 — Signal and switch control
- [ ] Route-controlled signal aspects using Loconautics/Create signal APIs.
- [ ] Lock switches while a route is reserved.
- [ ] Release routes only after the full train clears the protected path.
- [ ] Fail-safe red state on missing or stale data.

## 0.3.0 — Dispatch
- [ ] Network overview and dispatcher panel.
- [ ] Route request queue and priorities.
- [ ] Optional CC: Tweaked peripheral integration.

## Safety rules
- Unknown, conflicting or stale state must never grant a route.
- Failed train scans never clear the previous occupancy snapshot.
- Keep the server authoritative; clients only display synchronized state.
- Integrate through narrow adapters rather than duplicating Loconautics internals.
