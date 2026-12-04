package com.nexlab.loconauticsadvanced.railway.dispatch;

import com.nexlab.loconauticsadvanced.railway.electric.ElectrifiedRouteGuard;
import com.nexlab.loconauticsadvanced.railway.interlocking.RouteReservationManager;

import java.util.Objects;
import java.util.UUID;

/**
 * Dispatch entry point that checks electrical readiness before attempting an
 * atomic interlocking reservation. The reservation manager remains the final
 * authority for track occupancy and route conflicts.
 */
public final class ElectrifiedDispatchService {
    public enum Status {
        RESERVED,
        ALREADY_OWNED,
        POWER_BLOCKED,
        RESERVATION_REJECTED
    }

    public record Result(Status status, ElectrifiedRouteGuard.Decision powerDecision,
                         RouteReservationManager.Result reservationResult) {
        public Result {
            Objects.requireNonNull(status, "status");
        }
    }

    private final ElectrifiedRouteGuard powerGuard;

    public ElectrifiedDispatchService(ElectrifiedRouteGuard powerGuard) {
        this.powerGuard = Objects.requireNonNull(powerGuard, "powerGuard");
    }

    public Result request(RouteReservationManager reservations, String routeId, UUID trainId,
                          com.nexlab.loconauticsadvanced.railway.interlocking.RouteDefinition route,
                          ElectrifiedRouteGuard.PowerSnapshot power, long currentTick,
                          long powerMaxAgeTicks, long requestedPower, boolean electricTraction) {
        Objects.requireNonNull(reservations, "reservations");
        Objects.requireNonNull(routeId, "routeId");
        Objects.requireNonNull(trainId, "trainId");
        Objects.requireNonNull(route, "route");

        if (!route.id().equals(routeId)) {
            throw new IllegalArgumentException("Route definition ID does not match request");
        }

        ElectrifiedRouteGuard.Decision powerDecision =
                powerGuard.check(route, power, currentTick, powerMaxAgeTicks, requestedPower, electricTraction);
        if (!powerDecision.allowed()) {
            return new Result(Status.POWER_BLOCKED, powerDecision, null);
        }

        RouteReservationManager.Result reservationResult = reservations.reserve(routeId, trainId);
        if (reservationResult == RouteReservationManager.Result.RESERVED) {
            return new Result(Status.RESERVED, powerDecision, reservationResult);
        }
        if (reservationResult == RouteReservationManager.Result.ALREADY_OWNED) {
            return new Result(Status.ALREADY_OWNED, powerDecision, reservationResult);
        }
        return new Result(Status.RESERVATION_REJECTED, powerDecision, reservationResult);
    }
}
