package com.nexlab.loconauticsadvanced.railway.dispatch;

import com.nexlab.loconauticsadvanced.railway.electric.ElectricPowerNetwork;
import com.nexlab.loconauticsadvanced.railway.electric.ElectrifiedRouteGuard;
import com.nexlab.loconauticsadvanced.railway.interlocking.RouteDefinition;
import com.nexlab.loconauticsadvanced.railway.interlocking.RouteReservationManager;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ElectrifiedDispatchServiceTest {
    private final ElectrifiedDispatchService service =
            new ElectrifiedDispatchService(new ElectrifiedRouteGuard());
    private final UUID train = UUID.randomUUID();
    private final RouteDefinition route =
            new RouteDefinition("main-line", Set.of("a", "b"), Set.of());

    @Test
    void electricTrainCannotReserveRouteWithUnpoweredSection() {
        RouteReservationManager reservations = manager();
        var result = service.request(reservations, route.id(), train, route,
                power(Map.of("a", powered(), "b", isolated()), 50), 50, 20, 10, true);

        assertEquals(ElectrifiedDispatchService.Status.POWER_BLOCKED, result.status());
        assertTrue(reservations.ownerOfRoute(route.id()).isEmpty());
    }

    @Test
    void electricTrainReservesRouteWhenEverySectionIsPowered() {
        RouteReservationManager reservations = manager();
        var result = service.request(reservations, route.id(), train, route,
                power(Map.of("a", powered(), "b", powered()), 50), 50, 20, 10, true);

        assertEquals(ElectrifiedDispatchService.Status.RESERVED, result.status());
        assertEquals(train, reservations.ownerOfRoute(route.id()).orElseThrow());
        assertEquals(10, service.powerReservations().reservedPowerForSection("a"));
        assertTrue(service.releaseRoute(reservations, route.id(), train));
        assertEquals(0, service.powerReservations().reservedPowerForSection("a"));
    }

    @Test
    void powerReservationCanBeReleasedAfterTrackLockWasAlreadyCleared() {
        RouteReservationManager reservations = manager();
        var result = service.request(reservations, route.id(), train, route,
                power(Map.of("a", powered(), "b", powered()), 50), 50, 20, 10, true);
        assertEquals(ElectrifiedDispatchService.Status.RESERVED, result.status());

        assertTrue(reservations.release(route.id(), train));
        assertTrue(service.releaseRoute(reservations, route.id(), train));
        assertEquals(0, service.powerReservations().reservedPowerForSection("a"));
    }

    @Test
    void failedTrackReservationRollsBackElectricalReservation() {
        RouteReservationManager reservations = new RouteReservationManager();
        RouteDefinition main = new RouteDefinition("main-line", Set.of("a", "b"), Set.of("other"));
        RouteDefinition other = new RouteDefinition("other", Set.of("x"), Set.of("main-line"));
        reservations.register(main);
        reservations.register(other);
        UUID otherTrain = UUID.randomUUID();
        assertEquals(RouteReservationManager.Result.RESERVED, reservations.reserve("other", otherTrain));

        var result = service.request(reservations, main.id(), train, main,
                power(Map.of("a", powered(), "b", powered()), 50), 50, 20, 10, true);

        assertEquals(ElectrifiedDispatchService.Status.RESERVATION_REJECTED, result.status());
        assertEquals(0, service.powerReservations().reservedPowerForSection("a"));
    }

    @Test
    void dieselTrainCanReserveWithoutElectricalSnapshot() {
        RouteReservationManager reservations = manager();
        var result = service.request(reservations, route.id(), train, route,
                null, 50, 20, 0, false);

        assertEquals(ElectrifiedDispatchService.Status.RESERVED, result.status());
    }

    private RouteReservationManager manager() {
        RouteReservationManager manager = new RouteReservationManager();
        manager.register(route);
        return manager;
    }

    private static ElectrifiedRouteGuard.PowerSnapshot power(
            Map<String, ElectricPowerNetwork.SectionResult> sections, long tick) {
        return new ElectrifiedRouteGuard.PowerSnapshot(
                new ElectricPowerNetwork.Snapshot(sections, Map.of(), 100, 0), tick
        );
    }

    private static ElectricPowerNetwork.SectionResult powered() {
        return new ElectricPowerNetwork.SectionResult(
                ElectricPowerNetwork.SectionState.POWERED, "grid", 100, 0, 100, 100
        );
    }

    private static ElectricPowerNetwork.SectionResult isolated() {
        return new ElectricPowerNetwork.SectionResult(
                ElectricPowerNetwork.SectionState.ISOLATED, "grid", 0, 0, 100, 100
        );
    }
}
