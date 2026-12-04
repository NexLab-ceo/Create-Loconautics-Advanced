# Create: Loconautics Advanced

An addon for **Create: Loconautics** focused on advanced railway infrastructure, interlocking, electrification and dispatch systems.

## Target platform
- Minecraft 1.21.1
- NeoForge 21.1.x
- Java 21
- Create 6.0.x
- Create: Loconautics 0.1.4+

## Implemented foundations
- Atomic route reservation and conflict-aware route locking.
- Complete train occupancy snapshots from Loconautics' Sable train registry.
- Track-edge section identifiers derived from Create graph endpoints.
- Fail-closed behavior when the registry scan fails or becomes stale.
- Deterministic candidate route discovery and an in-memory route catalog.
- A Java-only railway power model with substations, voltage-aware contact sections, feeder isolators and priority-based locomotive load allocation.
- Persistent world storage for electrical sections, feeder links and substations, plus a server-side snapshot evaluator.
- Registered Railway Substation and Feeder Isolator blocks with persistent block entities; substations start disabled, and isolators can open/close feeder links.
- An interlocking dispatch entry point that requires fresh train occupancy and electrical snapshots.
- Atomic component-wide and per-section locomotive power reservations to prevent concurrent electric trains from overbooking supply.
- Optional electricity-mod detection for Create: Power Grid, Create: New Age and Create: Electro Energetics.
- A provider-neutral external measurement contract that preserves each mod's native units.
- An explicit rational energy-unit converter with conservative rounding and output caps; no guessed conversion ratios.
- An electrification-aware dispatch guard that blocks electric trains from routes with unpowered or stale electrical sections.
- Reflection-only Power Grid terminal-voltage telemetry adapter and optional substation voltage interlock.
- A read-only Electro Energetics train telemetry adapter and traction-readiness probe for compatible Create trains.
- A Create: New Age generator-coil adapter that feeds a Railway Substation through an explicit conversion ratio and output cap.

The addon reads the existing Loconautics train registry and Create travelling points. It does not replace train physics or duplicate basic signals.

**Current status:** the server-side occupancy bridge, route discovery foundation, electrical simulation core and first optional-mod compatibility probes are implemented. The external probes do not yet power Loconautics locomotives or merge the three mods' electrical networks. Persistent route setup, switch/signal actuation, electrical block entities, contact wires, Power Grid circuit participation, broader New Age source coverage, CEE/Sable traction compatibility, live dispatch wiring and in-game UI are still pending. See [ROADMAP.md](ROADMAP.md), [docs/loconautics-integration.md](docs/loconautics-integration.md) and [docs/electrification.md](docs/electrification.md).

## Build
Install JDK 21 and Gradle 8.12+, then run:
```bash
gradle clean check build
```
The mod jar is written to `build/libs/`.
