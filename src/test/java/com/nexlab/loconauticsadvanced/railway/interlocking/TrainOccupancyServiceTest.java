package com.nexlab.loconauticsadvanced.railway.interlocking;

import org.junit.jupiter.api.Test;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class TrainOccupancyServiceTest {
    @Test void routeRequestsFailClosedBeforeFirstSnapshot() {
        RouteReservationManager manager = new RouteReservationManager();
        manager.register(new RouteDefinition("route", Set.of("A"), Set.of()));
        TrainOccupancyService service = new TrainOccupancyService(manager, 5);
        assertEquals(TrainOccupancyService.RequestResult.OCCUPANCY_STALE,
                service.requestRoute("route", UUID.randomUUID(), 1));
    }

    @Test void routeRequestsFailClosedWhenSnapshotGetsStale() {
        RouteReservationManager manager = new RouteReservationManager();
        manager.register(new RouteDefinition("route", Set.of("A"), Set.of()));
        TrainOccupancyService service = new TrainOccupancyService(manager, 5);
        UUID train = UUID.randomUUID();
        assertTrue(service.publishSnapshot(10, Map.of(train, Set.of("X"))));
        assertEquals(TrainOccupancyService.RequestResult.RESERVED,
                service.requestRoute("route", train, 15));
        assertEquals(TrainOccupancyService.RequestResult.OCCUPANCY_STALE,
                service.requestRoute("route", train, 16));
    }

    @Test void unknownTrainCannotRequestRouteFromFreshSnapshot() {
        RouteReservationManager manager = new RouteReservationManager();
        manager.register(new RouteDefinition("route", Set.of("A"), Set.of()));
        TrainOccupancyService service = new TrainOccupancyService(manager, 5);
        assertTrue(service.publishSnapshot(10, Map.of()));
        assertEquals(TrainOccupancyService.RequestResult.TRAIN_NOT_PRESENT,
                service.requestRoute("route", UUID.randomUUID(), 10));
    }

    @Test void failedSnapshotDoesNotAdvanceFreshnessOrClearOldOccupancy() {
        RouteReservationManager manager = new RouteReservationManager();
        UUID trainA = UUID.randomUUID();
        UUID trainB = UUID.randomUUID();
        TrainOccupancyService service = new TrainOccupancyService(manager, 5);
        assertTrue(service.publishSnapshot(10, Map.of(trainA, Set.of("A"))));
        assertFalse(service.publishSnapshot(11, Map.of(trainA, Set.of("A"), trainB, Set.of("A"))));
        assertEquals(trainA, manager.ownerOfSection("A").orElseThrow());
        assertTrue(service.hasFreshSnapshot(15));
        assertFalse(service.publishSnapshot(10, Map.of()));
    }

    @Test void routeRequestValidationRequiresFreshSnapshotAndKnownTrain() {
        RouteReservationManager manager = new RouteReservationManager();
        TrainOccupancyService service = new TrainOccupancyService(manager, 5);
        UUID known = UUID.randomUUID();
        UUID unknown = UUID.randomUUID();

        assertTrue(service.publishSnapshot(10, Map.of(known, Set.of("A"))));
        assertEquals(TrainOccupancyService.RequestResult.READY,
                service.validateRouteRequest(known, 12));
        assertEquals(TrainOccupancyService.RequestResult.TRAIN_NOT_PRESENT,
                service.validateRouteRequest(unknown, 12));
        assertEquals(TrainOccupancyService.RequestResult.OCCUPANCY_STALE,
                service.validateRouteRequest(known, 16));
    }

    @Test void completeSnapshotRemovalReleasesRouteAndNotifiesElectricalReservations() {
        RouteReservationManager manager = new RouteReservationManager();
        UUID train = UUID.randomUUID();
        manager.register(new RouteDefinition("route", Set.of("A"), Set.of()));
        TrainOccupancyService service = new TrainOccupancyService(manager, 5);
        java.util.List<UUID> removed = new java.util.ArrayList<>();
        service.setTrainRemovalListener(removed::add);

        assertTrue(service.publishSnapshot(1, Map.of(train, Set.of("A"))));
        assertEquals(TrainOccupancyService.RequestResult.RESERVED,
                service.requestRoute("route", train, 1));
        assertTrue(service.publishSnapshot(2, Map.of()));

        assertTrue(manager.ownerOfRoute("route").isEmpty());
        assertTrue(manager.ownerOfSection("A").isEmpty());
        assertEquals(java.util.List.of(train), removed);
    }

    @Test void onlyConfirmedTrainRemovalClearsItsLocks() {
        RouteReservationManager manager = new RouteReservationManager();
        UUID train = UUID.randomUUID();
        manager.register(new RouteDefinition("route", Set.of("A"), Set.of()));
        TrainOccupancyService service = new TrainOccupancyService(manager, 5);
        assertTrue(service.publishSnapshot(1, Map.of(train, Set.of("A"))));
        service.clearAfterConfirmedRemoval(train);
        assertTrue(manager.ownerOfSection("A").isEmpty());
        manager.register(new RouteDefinition("route", Set.of("B"), Set.of()));
        assertEquals(TrainOccupancyService.RequestResult.TRAIN_NOT_PRESENT,
                service.requestRoute("route", train, 1));
    }
}
