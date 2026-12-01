package com.nexlab.loconauticsadvanced.railway.interlocking;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.Set;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class RouteReservationManagerTest {
    private RouteReservationManager manager;
    private UUID trainA;
    private UUID trainB;

    @BeforeEach
    void setUp() {
        manager = new RouteReservationManager();
        trainA = UUID.randomUUID();
        trainB = UUID.randomUUID();
        manager.registerAll(Set.of(
            new RouteDefinition("main_to_platform", Set.of("A", "B"), Set.of("crossing_to_yard")),
            new RouteDefinition("crossing_to_yard", Set.of("C", "D"), Set.of("main_to_platform")),
            new RouteDefinition("platform_to_siding", Set.of("B", "E"), Set.of())
        ));
    }

    @Test void reservesAvailableRoute() {
        assertEquals(RouteReservationManager.Result.RESERVED, manager.reserve("main_to_platform", trainA));
        assertEquals(trainA, manager.ownerOfRoute("main_to_platform").orElseThrow());
        assertEquals(trainA, manager.ownerOfSection("B").orElseThrow());
    }

    @Test void conflictingRouteIsRejected() {
        manager.reserve("main_to_platform", trainA);
        assertEquals(RouteReservationManager.Result.ROUTE_CONFLICT, manager.reserve("crossing_to_yard", trainB));
    }

    @Test void sharedOccupiedSectionIsRejected() {
        manager.reserve("main_to_platform", trainA);
        assertEquals(RouteReservationManager.Result.SECTION_OCCUPIED, manager.reserve("platform_to_siding", trainB));
    }

    @Test void sameTrainCanReassertItsRoute() {
        manager.reserve("main_to_platform", trainA);
        assertEquals(RouteReservationManager.Result.ALREADY_OWNED, manager.reserve("main_to_platform", trainA));
    }

    @Test void releasingOneOfTwoSameTrainRoutesKeepsSharedSectionLocked() {
        manager.reserve("main_to_platform", trainA);
        manager.reserve("platform_to_siding", trainA);
        assertTrue(manager.release("main_to_platform", trainA));
        assertEquals(trainA, manager.ownerOfSection("B").orElseThrow());
        assertEquals(RouteReservationManager.Result.SECTION_OCCUPIED,
                manager.reserve("main_to_platform", trainB));
    }

    @Test void physicalOccupancyIsNotClearedByRouteRelease() {
        manager.occupySection("A", trainA);
        manager.reserve("main_to_platform", trainA);
        manager.release("main_to_platform", trainA);
        assertEquals(trainA, manager.ownerOfSection("A").orElseThrow());
        assertFalse(manager.occupySection("A", trainB));
    }

    @Test void anotherTrainCannotReleaseReservation() {
        manager.reserve("main_to_platform", trainA);
        assertFalse(manager.release("main_to_platform", trainB));
        assertTrue(manager.release("main_to_platform", trainA));
        assertTrue(manager.ownerOfRoute("main_to_platform").isEmpty());
    }

    @Test void releaseAllClearsTrainReservationsAndOccupancy() {
        manager.reserve("main_to_platform", trainA);
        manager.occupySection("Z", trainA);
        manager.releaseAll(trainA);
        assertTrue(manager.ownerOfRoute("main_to_platform").isEmpty());
        assertTrue(manager.ownerOfSection("A").isEmpty());
        assertTrue(manager.ownerOfSection("Z").isEmpty());
    }

    @Test void unknownRouteFailsClosed() {
        assertEquals(RouteReservationManager.Result.UNKNOWN_ROUTE, manager.reserve("missing", trainA));
    }
}
