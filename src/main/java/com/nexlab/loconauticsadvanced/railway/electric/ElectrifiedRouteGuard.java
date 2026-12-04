package com.nexlab.loconauticsadvanced.railway.electric;

import com.nexlab.loconauticsadvanced.railway.interlocking.RouteDefinition;

import java.util.Objects;

/**
 * Prevents an electric train from being dispatched through an unpowered or
 * unknown contact section. Non-electric trains are not restricted by this
 * guard. This check is intentionally separate from atomic route reservation.
 */
public final class ElectrifiedRouteGuard {
    public enum Status {
        READY,
        STALE_POWER_DATA,
        UNKNOWN_SECTION,
        UNPOWERED_SECTION
    }

    public record Decision(Status status, String blockedSection) {
        public Decision {
            Objects.requireNonNull(status, "status");
        }

        public boolean allowed() {
            return status == Status.READY;
        }
    }

    public Decision check(RouteDefinition route, ElectricPowerNetwork.Snapshot power,
                          boolean electricTraction) {
        Objects.requireNonNull(route, "route");
        if (!electricTraction) {
            return new Decision(Status.READY, null);
        }
        if (power == null) {
            return new Decision(Status.STALE_POWER_DATA, null);
        }

        return route.sections().stream().sorted()
                .map(section -> {
                    ElectricPowerNetwork.SectionResult result = power.sections().get(section);
                    if (result == null) {
                        return new Decision(Status.UNKNOWN_SECTION, section);
                    }
                    if (result.state() != ElectricPowerNetwork.SectionState.POWERED) {
                        return new Decision(Status.UNPOWERED_SECTION, section);
                    }
                    return null;
                })
                .filter(Objects::nonNull)
                .findFirst()
                .orElseGet(() -> new Decision(Status.READY, null));
    }
}
