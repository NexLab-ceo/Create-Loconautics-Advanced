package com.nexlab.loconauticsadvanced.railway.electric;

import com.nexlab.loconauticsadvanced.railway.interlocking.RouteDefinition;

import java.util.Objects;

/**
 * Prevents an electric train from being dispatched through an unpowered or
 * unknown contact section. Non-electric trains are not restricted by this
 * guard. Power data must be recent and server-authoritative.
 */
public final class ElectrifiedRouteGuard {
    public enum Status {
        READY,
        STALE_POWER_DATA,
        UNKNOWN_SECTION,
        UNPOWERED_SECTION,
        INSUFFICIENT_POWER
    }

    public record PowerSnapshot(ElectricPowerNetwork.Snapshot snapshot, long sampledAtTick) {
        public PowerSnapshot {
            Objects.requireNonNull(snapshot, "snapshot");
            if (sampledAtTick < 0) {
                throw new IllegalArgumentException("sampledAtTick cannot be negative");
            }
        }
    }

    public record Decision(Status status, String blockedSection) {
        public Decision {
            Objects.requireNonNull(status, "status");
        }

        public boolean allowed() {
            return status == Status.READY;
        }
    }

    public Decision check(RouteDefinition route, PowerSnapshot power, long currentTick,
                          long maxAgeTicks, long requestedPower, boolean electricTraction) {
        Objects.requireNonNull(route, "route");
        if (requestedPower < 0) {
            throw new IllegalArgumentException("requestedPower cannot be negative");
        }
        if (!electricTraction) {
            return new Decision(Status.READY, null);
        }
        if (currentTick < 0 || maxAgeTicks < 0 || power == null
                || power.sampledAtTick() > currentTick
                || currentTick - power.sampledAtTick() > maxAgeTicks) {
            return new Decision(Status.STALE_POWER_DATA, null);
        }

        return route.sections().stream().sorted()
                .map(section -> {
                    ElectricPowerNetwork.SectionResult result = power.snapshot().sections().get(section);
                    if (result == null) {
                        return new Decision(Status.UNKNOWN_SECTION, section);
                    }
                    if (result.state() != ElectricPowerNetwork.SectionState.POWERED) {
                        return new Decision(Status.UNPOWERED_SECTION, section);
                    }
                    if (result.remainingPower() < requestedPower
                            || result.remainingSupply() < requestedPower) {
                        return new Decision(Status.INSUFFICIENT_POWER, section);
                    }
                    return null;
                })
                .filter(Objects::nonNull)
                .findFirst()
                .orElseGet(() -> new Decision(Status.READY, null));
    }
}
