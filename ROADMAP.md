# Roadmap

## 0.1.0 — Advanced Interlocking foundation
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
- [x] Atomically synchronize the live route catalog with the reservation manager.
- [x] Reject catalog replacement when it would mutate or remove a route still reserved by a train.
- [x] Accept route requests only for definitions present in the current discovered catalog.
- [ ] Persist route definitions and reservation state across world restarts.
- [ ] Add persistent interlocking controller block.
- [ ] Add route setup and status screen.
- [ ] Add in-world route status feedback.

## 0.1.1 — Railway electrification foundation
- [x] Java-only electrical network model.
- [x] Contact-section voltage and transfer limits.
- [x] Feeder links and isolator behavior.
- [x] Substation power injection.
- [x] Deterministic locomotive power allocation by priority.
- [x] Fail-closed handling for isolated sections, missing supply and voltage mismatch.
- [x] Persist electrical sections, feeder links and substations in world SavedData.
- [x] Railway Substation block and persistent block entity; disabled by default until a real source is connected.
- [x] Feeder Isolator block and persistent link block entity; right-click opens/closes the feeder connection.
- [ ] Contact wires, supports and catenary placement rules.
- [x] Optional-mod discovery for Power Grid, New Age and Electro Energetics.
- [x] Native-unit external electricity sample contract; provider values are never silently combined.
- [x] Explicit rational unit converter with floor rounding and a hard output cap; no implicit conversion ratio.
- [x] Read-only Power Grid terminal voltage adapter and substation voltage-compatibility interlock.
- [x] Read-only Electro Energetics train adapter for objects exposing CEE's extension interface.
- [x] CEE traction-readiness probe for overhead voltage, charged accumulators and creative sources.
- [x] New Age generator-coil output adapter connected to Railway Substation through an explicit rational conversion and output cap.
- [ ] Verify New Age generator hook against the exact upstream release and cover other source types.
- [ ] Export railway power to New Age motors/consumers through the supported New Age energy network API.
- [ ] Power Grid circuit connector and electrical distribution UI.
- [ ] Extract the Create Train instance from Loconautics/Sable wrappers and verify CEE mixin compatibility.
- [ ] Connect CEE pantograph/contact-wire state to Loconautics traction and route occupancy.
- [x] Evaluate persisted electrical topology on the server and publish timestamped power snapshots.
- [x] Expose electrification-aware route requests through the interlocking runtime, gated by fresh known-train occupancy.
- [x] Atomically reserve component-wide supply and per-section transfer headroom so concurrent trains cannot overbook traction supply; release it when routes clear or trains are confirmed removed.
- [ ] Connect route requests to an in-game UI and sample train-specific electrical loads.
- [ ] Regenerative braking and battery locomotives.

## 0.2.0 — Signal and switch control
- [ ] Route-controlled signal aspects using Loconautics/Create signal APIs.
- [ ] Lock switches while a route is reserved.
- [ ] Release routes only after the full train clears the protected path.
- [ ] Fail-safe red state on missing or stale data.

## 0.3.0 — Dispatch
- [ ] Network overview and dispatcher panel.
- [ ] Route request queue and priorities.
- [ ] Station stops, dwell times and schedules.
- [ ] Optional CC: Tweaked peripheral integration.

## Safety rules
- Unknown, conflicting or stale state must never grant a route.
- Failed train scans never clear the previous occupancy snapshot.
- Electrical isolation and voltage mismatch never grant traction power.
- Keep the server authoritative; clients only display synchronized state.
- Integrate through narrow adapters rather than duplicating Loconautics internals.
