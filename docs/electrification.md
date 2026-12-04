# Railway electrification foundation

The first electrical milestone is a deterministic Java-only network model. It is intentionally separate from Minecraft block registration and from Create's kinetic stress system.

## Model

- **Contact sections** have a nominal voltage, a maximum transferable power and an enabled/isolated state.
- **Feeder links** connect sections. A disabled link represents an open isolator and splits the electrical network.
- **Substations** inject a configured power capacity at a section and voltage.
- **Train loads** request power from the contact section currently occupied by the locomotive. Higher-priority loads are allocated first; UUID order breaks ties deterministically.
- **Snapshots** report section state, per-train allocation, available power and allocated power.

The evaluator fails closed for unknown sections, rejects duplicate train loads, and never treats a disabled section or a voltage mismatch as powered.

## Deliberate boundaries

This is the simulation foundation, not yet an in-game electrical system. No contact wire, pole, transformer, substation block, pantograph, locomotive motor, or external energy capability is registered yet. The next integration stage must:
1. Add server-side block entities for substations, feeder links and section isolators.
2. Connect generation to a supported energy API rather than assuming Create rotational stress is electricity.
3. Derive contact sections from Create track topology and persist their configuration.
4. Read locomotive position and electrical compatibility from the supported Loconautics train API.
5. Synchronize only authoritative power snapshots to clients.
6. Make electric traction fail safe when power data is absent or stale.

## Safety rules

- An open feeder link electrically separates its two sides.
- A disabled contact section is isolated.
- A locomotive never receives more than its requested power, its section limit, or the remaining network capacity.
- Higher priority loads are served first; equal priorities are deterministic.
- Voltage mismatch never grants traction power.
