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
| Create: Power Grid | Physics-based circuit voltage/current | Optional terminal telemetry reader implemented; no network mutation or locomotive load injection |
| Create: New Age | Generation, motors, solar and reactor systems | Mod presence detection implemented; a supported generation/storage bridge is still pending |
| Create: Electro Energetics | Distribution, transformers and electric trains | Optional read-only train telemetry probe implemented for trains exposing CEE's ICEETrainExtension; Sable/Loconautics train compatibility is not assumed |

### Power Grid

PowerGridTelemetryReader uses reflection to read voltage and current from a Power Grid ElectricBehaviour attached to a block entity. It does not compile against Power Grid classes, change the circuit, or assume that a Power Grid circuit is interchangeable with another mod's electrical network.

### Electro Energetics

ElectroEnergeticsTrainReader reads the CEE train extension's reported voltage, current and accumulator state when the Loconautics train object actually exposes ICEETrainExtension. CEE's public source currently adds this extension to Create's Train class; it is not safe to assume every Sable train uses that class. Unsupported or mixed snapshots return empty rather than fabricated readings.

### New Age

New Age's generators, motors, solar/heat systems and reactor systems are detected as an optional dependency. No direct energy bridge is enabled yet. We must inspect and use its supported 1.21.1 API before transferring power; rotational stress, heat and electrical power must not be conflated.

## Integration architecture

These mods have different electrical models. We must not add their output together as if they shared one universal unit. Each adapter reports values in its native model, and a future explicit converter will define voltage, current, power limits, losses and direction. Where no safe conversion exists, the integration remains telemetry-only.

## Deliberate boundaries

No Loconautics Advanced contact wire, pole, transformer, substation block, pantograph or locomotive motor is registered yet. The next steps are:
1. Inspect New Age's 1.21.1 energy interfaces and implement a read-only source adapter.
2. Confirm CEE's actual compatibility with Loconautics/Sable train instances before enabling traction control.
3. Add a Power Grid connector/device bridge only through its supported circuit API.
4. Add persistent electrical sections, substations, feeder isolators and catenary.
5. Connect route reservations to powered/de-energized sections.
6. Synchronize authoritative electrical snapshots to clients.
7. Make electric traction fail safe when power data is absent or stale.

## Safety rules

- An open feeder link electrically separates its two sides.
- A disabled contact section is isolated.
- A locomotive never receives more than its requested power, its section limit, or the remaining network capacity.
- Higher priority loads are served first; equal priorities are deterministic.
- Voltage mismatch never grants traction power.
- Missing, stale or incompatible external telemetry never grants traction power.
