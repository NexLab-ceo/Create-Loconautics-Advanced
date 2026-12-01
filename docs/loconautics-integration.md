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
The adapter is currently a discovery primitive; it is not yet used for route
construction or signal control.

## Current limitations

This is still not a playable route interlocking implementation. The graph
snapshot is not yet used to discover entry-to-exit paths, determine switch
conflicts, reserve routes, or command signals. Those stages require graph
path algorithms, persistent route definitions, and in-game validation.

The adapter is intentionally fail-closed. A Loconautics internal API change
may temporarily stop snapshots and therefore deny route requests rather than
silently release locks.
