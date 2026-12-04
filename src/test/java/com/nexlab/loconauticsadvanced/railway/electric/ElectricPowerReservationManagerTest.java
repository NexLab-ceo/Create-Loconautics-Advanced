package com.nexlab.loconauticsadvanced.railway.electric;

import com.nexlab.loconauticsadvanced.railway.interlocking.RouteDefinition;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ElectricPowerReservationManagerTest {
    private final ElectricPowerReservationManager manager = new ElectricPowerReservationManager();
    private final RouteDefinition route = new RouteDefinition("main", Set.of("A"), Set.of());
    private final RouteDefinition parallelRoute = new RouteDefinition("parallel", Set.of("B"), Set.of());
    private final UUID trainA = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private final UUID trainB = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @Test
    void reservationsPreventPowerOversubscriptionAndReleaseCapacity() {
        var power = snapshot(100, 100, 50);

        assertEquals(ElectricPowerReservationManager.Result.RESERVED,
                manager.reserve(route, trainA, 70, power, 50, 20));
        assertEquals(ElectricPowerReservationManager.Result.INSUFFICIENT_POWER,
                manager.reserve(parallelRoute, trainB, 40, power, 50, 20));
        assertEquals(70, manager.reservedPowerForSection("A"));

        assertTrue(manager.release(trainA));
        assertEquals(ElectricPowerReservationManager.Result.RESERVED,
                manager.reserve(parallelRoute, trainB, 40, power, 50, 20));
        assertEquals(40, manager.reservedPowerForSection("B"));
    }

    @Test
    void oneTrainCannotReserveDifferentElectricalRoutes() {
        var power = snapshot(100, 100, 50);
        RouteDefinition other = new RouteDefinition("branch", Set.of("C"), Set.of());

        assertEquals(ElectricPowerReservationManager.Result.RESERVED,
                manager.reserve(route, trainA, 20, power, 50, 20));
        assertEquals(ElectricPowerReservationManager.Result.ALREADY_RESERVED,
                manager.reserve(route, trainA, 20, power, 50, 20));
        assertEquals(ElectricPowerReservationManager.Result.TRAIN_ALREADY_RESERVED,
                manager.reserve(other, trainA, 20, power, 50, 20));
    }

    @Test
    void stalePowerSnapshotCannotReserveCapacity() {
        assertEquals(ElectricPowerReservationManager.Result.STALE_POWER_DATA,
                manager.reserve(route, trainA, 10, snapshot(100, 100, 1), 50, 20));
        assertTrue(manager.reservationFor(trainA).isEmpty());
    }

    private static ElectrifiedRouteGuard.PowerSnapshot snapshot(
            long remainingSectionPower, long remainingSupply, long tick) {
        ElectricPowerNetwork.SectionResult result = new ElectricPowerNetwork.SectionResult(
                ElectricPowerNetwork.SectionState.POWERED, "grid", 100, 0,
                remainingSectionPower, remainingSupply
        );
        return new ElectrifiedRouteGuard.PowerSnapshot(
                new ElectricPowerNetwork.Snapshot(
                        Map.of("A", result, "B", result, "C", result), Map.of(), 100, 0
                ), tick
        );
    }
}
