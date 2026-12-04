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
- Optional electricity-mod detection for Create: Power Grid, Create: New Age and Create: Electro Energetics.
- Reflection-only Power Grid terminal voltage/current telemetry.
- A read-only Electro Energetics train telemetry probe for compatible train objects.

The addon reads the existing Loconautics train registry and Create travelling points. It does not replace train physics or duplicate basic signals.

**Current status:** the server-side occupancy bridge, route discovery foundation, electrical simulation core and first optional-mod compatibility probes are implemented. The external probes do not yet power Loconautics locomotives or merge the three mods' electrical networks. Persistent route setup, switch/signal actuation, electrical block entities, contact wires, New Age energy transfer, CEE/Sable traction compatibility and in-game UI are still pending. See [ROADMAP.md](ROADMAP.md), [docs/loconautics-integration.md](docs/loconautics-integration.md) and [docs/electrification.md](docs/electrification.md).

## Build
Install JDK 21 and Gradle 8.12+, then run:
```bash
gradle clean check build
```
The mod jar is written to `build/libs/`.
