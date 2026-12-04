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
    void dieselTrainDoesNotRequirePoweredSections() {
        assertTrue(guard.check(route, null, false).allowed());
    }

    @Test
    void electricTrainFailsClosedWithoutPowerSnapshot() {
        assertEquals(ElectrifiedRouteGuard.Status.STALE_POWER_DATA,
                guard.check(route, null, true).status());
    }

    @Test
    void electricTrainIsBlockedByUnknownSection() {
        ElectricPowerNetwork.Snapshot snapshot = new ElectricPowerNetwork.Snapshot(
                Map.of("section-a", powered()), Map.of(), 100, 0
        );

        ElectrifiedRouteGuard.Decision decision = guard.check(route, snapshot, true);
        assertEquals(ElectrifiedRouteGuard.Status.UNKNOWN_SECTION, decision.status());
        assertEquals("section-b", decision.blockedSection());
    }

    @Test
    void electricTrainIsBlockedByIsolatedSection() {
        ElectricPowerNetwork.Snapshot snapshot = new ElectricPowerNetwork.Snapshot(
                Map.of(
                        "section-a", powered(),
                        "section-b", new ElectricPowerNetwork.SectionResult(
                                ElectricPowerNetwork.SectionState.ISOLATED, 0, 0, 100
                        )
                ), Map.of(), 100, 0
        );

        assertEquals(ElectrifiedRouteGuard.Status.UNPOWERED_SECTION,
                guard.check(route, snapshot, true).status());
    }

    @Test
    void electricTrainCanUseFullyPoweredRoute() {
        ElectricPowerNetwork.Snapshot snapshot = new ElectricPowerNetwork.Snapshot(
                Map.of("section-a", powered(), "section-b", powered()),
                Map.of(), 100, 0
        );

        assertTrue(guard.check(route, snapshot, true).allowed());
    }

    private static ElectricPowerNetwork.SectionResult powered() {
        return new ElectricPowerNetwork.SectionResult(
                ElectricPowerNetwork.SectionState.POWERED, 100, 0, 100
        );
    }
}
