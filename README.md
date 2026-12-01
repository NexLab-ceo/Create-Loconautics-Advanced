# Create: Loconautics Advanced

An addon for **Create: Loconautics** focused on advanced railway infrastructure, interlocking and dispatch systems.

## Target platform
- Minecraft 1.21.1
- NeoForge 21.1.x
- Java 21
- Create 6.0.x
- Create: Loconautics 0.1.4+

## First milestone: Advanced Interlocking
- Atomic route reservation.
- Conflict-aware route locking.
- Section occupancy tracking.
- Same-train reservation reuse.
- Safe release when a train clears a route.
- Unit tests for conflicting and concurrent reservations.

This addon extends the existing Create/Loconautics railway graph and signal infrastructure; it does not replace train physics or duplicate existing signals.

## Build
Install JDK 21 and Gradle 8.12+, then run:
```bash
gradle build
```
The mod jar is written to `build/libs/`.

See [ROADMAP.md](ROADMAP.md) for milestones.
