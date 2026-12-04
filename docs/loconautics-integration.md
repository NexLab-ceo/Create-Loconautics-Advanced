# Loconautics integration notes

## Runtime source

The supported Loconautics 1.21.1 line stores trains in
`com.lycoris.loconautics.trainphysics.state.SableTrainRegistry`. Its
`all()` method returns registered Sable trains. Each train exposes an
immutable UUID through `id()` and its current car through `car()`. A car
contains its carriage rail and bogey rail carriages; each Loconautics
`RailCarriage` exposes leading and trailing Create `TravellingPoint`
instances.

The adapter reads the two points from every carriage and bogey, then uses
their Create track-edge endpoint locations to form stable, direction-neutral
section identifiers. It uses reflection so the addon does not need to compile
against Loconautics' internal classes, which are not a stable public API.

## Safety behavior

- A complete registry scan is required before occupancy is replaced.
- If any train cannot be inspected, the scan is discarded in full.
- Failed scans do not clear old occupied sections.
- The complete snapshot is sampled every 5 server ticks.
- Route requests are denied when the last successful snapshot is older than
  20 ticks.
- Track-edge section keys are based on dimension and both endpoint coordinates,
  sorted so travel direction does not affect identity.

## Create railway graph adapter

A second read-only adapter now inspects Create's server-side
`GlobalRailwayManager.trackNetworks`. For each graph it extracts node keys,
unique undirected track-edge sections, curved-edge metadata, and signal
boundaries (signal UUID, host edge, position, block-entity positions on each
side, and each side's signal type).

The adapter returns an immutable snapshot or no snapshot at all. The server
samples it every 20 ticks and retains the last complete snapshot if a scan
fails. It does not write to Create's graph, signal groups, or signal states.

## Route discovery and reservation catalog

RailwayPathPlanner uses deterministic breadth-first search between selected
sides of two signals on the same Create graph. It includes both signal host
sections in the candidate path and records each traversed junction's incoming,
outgoing, and alternative branch sections.

RailwayRouteCatalog discovers reachable signal-side pairs and derives
symmetric conflicts for incompatible branch choices at shared junctions.
Shared track sections are protected independently by the reservation manager's
section locks.

The server synchronizes discovered definitions into the reservation manager
as one atomic catalog replacement. If a topology update would remove or alter
a route that a train still owns, the replacement is rejected and the old
reservations remain intact. Route requests also verify that the supplied
definition exactly matches the current discovered catalog before asking the
electrical dispatch layer to reserve it.

## Current limitations

This is a route-discovery and reservation foundation, not yet a complete
playable interlocking system. It does not yet command Create/Loconautics signal
aspects or switch states, and route release is not yet driven by proof that the
entire train has cleared every protected section. Route persistence, in-game
route setup UI, and end-to-end validation in a live Minecraft world remain
unfinished.

The adapter is intentionally fail-closed. A Loconautics internal API change
may temporarily stop snapshots and therefore deny route requests rather than
silently release locks.
