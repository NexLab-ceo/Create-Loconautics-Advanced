package com.nexlab.loconauticsadvanced.railway.electric;

import com.nexlab.loconauticsadvanced.railway.interlocking.RouteDefinition;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ElectrifiedRouteGuardTest {
    private final ElectrifiedRouteGuard guard = new ElectrifiedRouteGuard();
    private final RouteDefinition route = new RouteDefinition(
            "route-a", Set.of("section-a", "section-b"), Set.of()
    );

    @Test
    void dieselTrainDoesNotRequirePowerSnapshot() {
        assertTrue(guard.check(route, null, 100, 20, 0, false).allowed());
    }

    @Test
    void electricTrainFailsClosedWithoutPowerSnapshot() {
        assertEquals(ElectrifiedRouteGuard.Status.STALE_POWER_DATA,
                guard.check(route, null, 100, 20, 10, true).status());
    }

    @Test
    void electricTrainFailsClosedOnStaleOrFutureSnapshot() {
        ElectrifiedRouteGuard.PowerSnapshot stale = snapshot(Map.of(
                "section-a", powered(), "section-b", powered()
        ), 10);
        ElectrifiedRouteGuard.PowerSnapshot future = snapshot(Map.of(
                "section-a", powered(), "section-b", powered()
        ), 101);

        assertEquals(ElectrifiedRouteGuard.Status.STALE_POWER_DATA,
                guard.check(route, stale, 100, 20, 10, true).status());
        assertEquals(ElectrifiedRouteGuard.Status.STALE_POWER_DATA,
                guard.check(route, future, 100, 20, 10, true).status());
    }

    @Test
    void electricTrainIsBlockedByUnknownSection() {
        ElectrifiedRouteGuard.PowerSnapshot snapshot = snapshot(Map.of("section-a", powered()), 95);

        ElectrifiedRouteGuard.Decision decision = guard.check(route, snapshot, 100, 20, 10, true);
        assertEquals(ElectrifiedRouteGuard.Status.UNKNOWN_SECTION, decision.status());
        assertEquals("section-b", decision.blockedSection());
    }

    @Test
    void electricTrainIsBlockedByIsolatedSection() {
        ElectrifiedRouteGuard.PowerSnapshot snapshot = snapshot(Map.of(
                "section-a", powered(),
                "section-b", new ElectricPowerNetwork.SectionResult(
                        ElectricPowerNetwork.SectionState.ISOLATED, "grid", 0, 0, 100, 100
                )
        ), 95);

        assertEquals(ElectrifiedRouteGuard.Status.UNPOWERED_SECTION,
                guard.check(route, snapshot, 100, 20, 10, true).status());
    }

    @Test
    void electricTrainIsBlockedWhenRemainingSupplyIsTooSmall() {
        ElectricPowerNetwork.SectionResult limited = new ElectricPowerNetwork.SectionResult(
                ElectricPowerNetwork.SectionState.POWERED, "grid", 100, 95, 100, 5
        );
        ElectrifiedRouteGuard.PowerSnapshot snapshot = snapshot(Map.of(
                "section-a", limited, "section-b", powered()
        ), 95);

        assertEquals(ElectrifiedRouteGuard.Status.INSUFFICIENT_POWER,
                guard.check(route, snapshot, 100, 20, 10, true).status());
    }

    @Test
    void electricTrainCanUseFullyPoweredRoute() {
        ElectrifiedRouteGuard.PowerSnapshot snapshot = snapshot(Map.of(
                "section-a", powered(), "section-b", powered()
        ), 95);

        assertTrue(guard.check(route, snapshot, 100, 20, 10, true).allowed());
    }

    private static ElectrifiedRouteGuard.PowerSnapshot snapshot(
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
}
