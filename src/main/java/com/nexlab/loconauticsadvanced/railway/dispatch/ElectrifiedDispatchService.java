package com.nexlab.loconauticsadvanced.railway.dispatch;

import com.nexlab.loconauticsadvanced.railway.electric.ElectricPowerReservationManager;
import com.nexlab.loconauticsadvanced.railway.electric.ElectrifiedRouteGuard;
import com.nexlab.loconauticsadvanced.railway.interlocking.RouteDefinition;
import com.nexlab.loconauticsadvanced.railway.interlocking.RouteReservationManager;

import java.util.Objects;
import java.util.UUID;

/**
 * Dispatch entry point that checks and reserves electrical capacity before
 * attempting an atomic interlocking reservation.
 */
public final class ElectrifiedDispatchService {
    public enum Status {
        RESERVED,
        ALREADY_OWNED,
        POWER_BLOCKED,
        RESERVATION_REJECTED
    }

    public record Result(Status status, ElectrifiedRouteGuard.Decision powerDecision,
                         ElectricPowerReservationManager.Result powerReservationResult,
                         RouteReservationManager.Result reservationResult) {
        public Result {
            Objects.requireNonNull(status, "status");
        }
    }

    private final ElectrifiedRouteGuard powerGuard;
    private final ElectricPowerReservationManager powerReservations;

    public ElectrifiedDispatchService(ElectrifiedRouteGuard powerGuard) {
        this(powerGuard, new ElectricPowerReservationManager());
    }

    public ElectrifiedDispatchService(ElectrifiedRouteGuard powerGuard,
                                      ElectricPowerReservationManager powerReservations) {
        this.powerGuard = Objects.requireNonNull(powerGuard, "powerGuard");
        this.powerReservations = Objects.requireNonNull(powerReservations, "powerReservations");
    }

    public Result request(RouteReservationManager reservations, String routeId, UUID trainId,
                          RouteDefinition route, ElectrifiedRouteGuard.PowerSnapshot power,
                          long currentTick, long powerMaxAgeTicks, long requestedPower,
                          boolean electricTraction) {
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
            return new Result(Status.POWER_BLOCKED, powerDecision, null, null);
        }

        ElectricPowerReservationManager.Result powerResult = null;
        if (electricTraction) {
            powerResult = powerReservations.reserve(
                    route, trainId, requestedPower, power, currentTick, powerMaxAgeTicks
            );
            if (powerResult != ElectricPowerReservationManager.Result.RESERVED
                    && powerResult != ElectricPowerReservationManager.Result.ALREADY_RESERVED) {
                return new Result(Status.POWER_BLOCKED, powerDecision, powerResult, null);
            }
        }

        RouteReservationManager.Result reservationResult = reservations.reserve(routeId, trainId);
        if (reservationResult == RouteReservationManager.Result.RESERVED) {
            return new Result(Status.RESERVED, powerDecision, powerResult, reservationResult);
        }
        if (reservationResult == RouteReservationManager.Result.ALREADY_OWNED) {
            return new Result(Status.ALREADY_OWNED, powerDecision, powerResult, reservationResult);
        }

        if (electricTraction) {
            powerReservations.release(trainId);
        }
        return new Result(Status.RESERVATION_REJECTED, powerDecision, powerResult, reservationResult);
    }

    /** Releases electrical capacity when the train clears or is confirmed removed. */
    public boolean releaseTrainPower(UUID trainId) {
        return powerReservations.release(trainId);
    }

    public boolean releaseRoute(RouteReservationManager reservations, String routeId, UUID trainId) {
        boolean released = reservations.release(routeId, trainId);
        boolean powerReleased = powerReservations.reservationFor(trainId)
                .filter(reservation -> reservation.routeId().equals(routeId))
                .map(reservation -> powerReservations.release(trainId))
                .orElse(false);
        return released || powerReleased;
    }

    public ElectricPowerReservationManager powerReservations() {
        return powerReservations;
    }
}
