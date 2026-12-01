# Create: Loconautics Advanced

An addon for **Create: Loconautics** focused on advanced railway infrastructure, interlocking and dispatch systems.

## Target platform
- Minecraft 1.21.1
- NeoForge 21.1.x
- Java 21
- Create 6.0.x
- Create: Loconautics 0.1.4+

## First milestone: Advanced Interlocking
- Atomic route reservation and conflict-aware route locking.
- Complete train occupancy snapshots from Loconautics' Sable train registry.
- Track-edge section identifiers derived from Create graph endpoints.
- Fail-closed behavior when the registry scan fails or becomes stale.
- Isolated JUnit tests for route and occupancy safety.

The addon reads the existing Loconautics train registry and Create travelling points. It does not replace train physics or duplicate basic signals.

**Current status:** the Java core and first server-side occupancy bridge are implemented. Route discovery/configuration, junction and switch locking, signal integration, persistence, and in-game blocks/UI are not implemented yet. See [ROADMAP.md](ROADMAP.md) and [docs/loconautics-integration.md](docs/loconautics-integration.md).

## Build
Install JDK 21 and Gradle 8.12+, then run:
```bash
gradle clean check build
```
The mod jar is written to `build/libs/`.

See [ROADMAP.md](ROADMAP.md) for milestones.
