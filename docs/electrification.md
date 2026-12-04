# Railway electrification and external mod integrations

The electrical foundation is a deterministic Java-only network model. It is intentionally separate from Minecraft block registration and from Create's kinetic stress system.

## Internal model

- **Contact sections** have a nominal voltage, a maximum transferable power and an enabled/isolated state.
- **Feeder links** connect sections. A disabled link represents an open isolator and splits the electrical network.
- **Substations** inject a configured power capacity at a section and voltage.
- **Train loads** request power from the contact section currently occupied by the locomotive. Higher-priority loads are allocated first; UUID order breaks ties deterministically.
- **Snapshots** report section state, per-train allocation, available power and allocated power.

The evaluator fails closed for unknown sections, rejects duplicate train loads, and never treats a disabled section or a voltage mismatch as powered.

## Optional integrations

All three integrations are optional. Loconautics Advanced must still load if none of them is installed.

| Mod | Intended role | Current bridge status |
|---|---|---|
| Create: Power Grid | Physics-based circuit simulation and voltage telemetry | Voltage-only terminal telemetry and substation voltage-compatibility guard; no current/power transfer |
| Create: New Age | Generation, motors, solar and reactor systems | Optional generator-coil output drain implemented through its native `takeGeneratedEnergy()` hook; native units are preserved |
| Create: Electro Energetics | Distribution, transformers and electric trains | Optional read-only train telemetry probe implemented for trains exposing CEE's ICEETrainExtension; Sable/Loconautics train compatibility is not assumed |

### Power Grid

PowerGridTelemetryReader uses reflection to read terminal voltage only from a Power Grid ElectricBehaviour attached to a block entity. Power Grid's external floating terminal exposes voltage, but its inherited current accessor is not a real terminal-current measurement; the adapter therefore omits current and wattage rather than inventing them. A substation may optionally reference a Power Grid terminal; New Age output is accepted only while the observed terminal voltage matches the substation voltage within a configured tolerance. It does not compile against Power Grid classes, change the circuit, or infer current/power from voltage alone.

### Electro Energetics

ElectroEnergeticsTrainReader reads the CEE train extension's reported voltage, current and accumulator state when the Loconautics train object actually exposes ICEETrainExtension. CEE's public source currently adds this extension to Create's Train class; it is not safe to assume every Sable train uses that class. Unsupported or mixed snapshots return empty rather than fabricated readings.

### New Age

New Age's generator-coil block entity is supported through a narrow reflection adapter for its public `takeGeneratedEnergy()` hook. A Railway Substation can be linked to a generator position with an explicit rational conversion ratio; the substation drains the generator buffer every server tick, aggregates output for the network evaluation interval, applies a hard output cap and publishes the converted supply. If a Power Grid voltage reference is configured, the source is gated off whenever the reference is missing or out of tolerance. New Age values are never silently reinterpreted as watts. The link currently has a code-level configuration API but no in-game screen. New Age motors are consumers rather than sources, so exporting railway power back into the New Age network is still pending. Solar heating plates and reactor heat are thermal inputs, not electrical output; they must drive a compatible generator before the railway can consume electricity. Other New Age sources still need their own verified adapters.

## Integration architecture

These mods have different electrical models. We must not add their output together as if they shared one universal unit. Each adapter reports values in its native model. New Age buffer units and Power Grid / Electro Energetics voltage readings are not interchangeable. `NativeEnergyConverter` now provides an explicit rational conversion with floor rounding and a hard output cap; no default ratio is supplied. A future server config must define the energy-per-tick ratio, voltage, current, power limits, losses and direction. Where no safe conversion exists, the integration remains telemetry-only.

## Deliberate boundaries

The Railway Substation block creates a contact section and substation record in world data. It is disabled with zero output by default, so it cannot create phantom power before a real external source is connected. It now has a server ticker that can pull the New Age generator-coil output adapter through an explicit conversion profile. The Feeder Isolator stores a persistent link between two configured sections; right-clicking opens or closes that link. Both blocks currently use simple placeholder models and do not yet have configuration screens. Contact wires, poles, transformers, pantographs and locomotive motors are not registered yet. The next steps are:
1. Verify the New Age generator adapter against the exact upstream 1.21.1 release and add adapters for any other electrical source types.
2. Extract the underlying Create Train from Loconautics/Sable wrappers, then confirm CEE mixin compatibility before enabling traction control.
3. Add a Power Grid connector/device bridge only through its supported circuit API.
4. Add contact wires, poles and catenary placement rules, then expose substation/isolator configuration in a block UI.
5. Connect route reservations to powered/de-energized sections.
6. Connect the new electrification-aware dispatch guard to the live route request UI and power snapshot service.
7. Synchronize authoritative electrical snapshots to clients.
8. Make electric traction fail safe when power data is absent or stale.

## Persistence and server evaluation

`RailwayElectricalSavedData` stores contact sections, feeder links and substations in the overworld SavedData file, shared across dimensions. Invalid persisted links and sources are discarded during load so broken references cannot create phantom supply. `RailwayElectricalRuntime` evaluates this topology every five server ticks and publishes a timestamped snapshot. The interlocking runtime exposes `requestRoute(...)`, which first verifies that the train is present in a fresh complete occupancy snapshot, then checks the latest electrical snapshot and available headroom before reserving an electric train's route. `ElectricPowerReservationManager` atomically reserves that headroom per section so concurrent requests cannot overbook the same supply; reservations are released when the route clears or the train is confirmed removed.

## Route dispatch interlock

`ElectrifiedRouteGuard` checks that every section in an electric train's requested route exists and is powered. It rejects missing, stale, future-dated, isolated or otherwise unpowered section data, and also checks both component-wide remaining supply and each section's remaining transfer headroom against the requested train power. `ElectrifiedDispatchService` runs this check before asking the existing `RouteReservationManager` to reserve the route. Diesel trains bypass the electrical requirement, while track conflicts and occupancy remain controlled by the reservation manager. This service is a tested foundation and is exposed by the server runtime; it is not yet wired to an in-game route request screen or train-specific electrical load sampling.

## Safety rules

- An open feeder link electrically separates its two sides.
- A disabled contact section is isolated.
- A locomotive never receives more than its requested power, its section limit, or the remaining network capacity.
- Higher priority loads are served first; equal priorities are deterministic.
- Voltage mismatch never grants traction power.
- Missing, stale or incompatible external telemetry never grants traction power.
