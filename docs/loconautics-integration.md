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

## Current limitations

This is the first runtime occupancy bridge, not yet a full route interlocking
implementation. It tracks the edge currently under each leading/trailing
travelling point; route topology discovery, junction path reservations,
switch locking, signal integration and persistence remain future work.

The adapter is intentionally fail-closed. A Loconautics internal API change
may temporarily stop snapshots and therefore deny route requests rather than
silently release locks.
