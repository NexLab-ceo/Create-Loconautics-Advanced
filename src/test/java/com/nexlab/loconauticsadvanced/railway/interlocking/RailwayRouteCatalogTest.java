package com.nexlab.loconauticsadvanced.railway.interlocking;

import com.nexlab.loconauticsadvanced.railway.integration.CreateRailwayGraphSnapshotReader;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RailwayRouteCatalogTest {
    @Test
    void discoversReachableSignalSideRoutesAndSymmetricJunctionConflicts() {
        UUID graphId = UUID.randomUUID();
        UUID westEntry = UUID.randomUUID();
        UUID southEntry = UUID.randomUUID();
        UUID eastExit = UUID.randomUUID();
        var edges = List.of(
                new CreateRailwayGraphSnapshotReader.Edge("X-A", "X", "A", false),
                new CreateRailwayGraphSnapshotReader.Edge("A-B", "A", "B", false),
                new CreateRailwayGraphSnapshotReader.Edge("D-B", "D", "B", true),
                new CreateRailwayGraphSnapshotReader.Edge("B-C", "B", "C", false),
                new CreateRailwayGraphSnapshotReader.Edge("D-E", "D", "E", false),
                new CreateRailwayGraphSnapshotReader.Edge("C-Y", "C", "Y", false));
        var signals = List.of(
                new CreateRailwayGraphSnapshotReader.Signal(westEntry, "X-A", "X", "A", 1,
                        Set.of("1,0,0"), Set.of(), "ENTRY_SIGNAL", "ENTRY_SIGNAL"),
                new CreateRailwayGraphSnapshotReader.Signal(southEntry, "D-E", "D", "E", 1,
                        Set.of("2,0,0"), Set.of(), "ENTRY_SIGNAL", "ENTRY_SIGNAL"),
                new CreateRailwayGraphSnapshotReader.Signal(eastExit, "C-Y", "C", "Y", 1,
                        Set.of(), Set.of("3,0,0"), "ENTRY_SIGNAL", "ENTRY_SIGNAL"));
        var graph = new CreateRailwayGraphSnapshotReader.Graph(graphId,
                Set.of("X", "A", "B", "C", "D", "E", "Y"), edges, signals);

        var catalog = RailwayRouteCatalog.discover(new CreateRailwayGraphSnapshotReader.Snapshot(List.of(graph)));
        String westToEast = RailwayRouteCatalog.routeId(graphId, westEntry, true, eastExit, false);
        String southToEast = RailwayRouteCatalog.routeId(graphId, southEntry, true, eastExit, false);

        assertTrue(catalog.definitions().containsKey(westToEast));
        assertTrue(catalog.definitions().containsKey(southToEast));
        assertEquals(Set.of("X-A", "A-B", "B-C", "C-Y"), catalog.definitions().get(westToEast).sections());
        assertEquals(Set.of("D-E", "D-B", "B-C", "C-Y"), catalog.definitions().get(southToEast).sections());
        assertTrue(catalog.definitions().get(westToEast).conflicts().contains(southToEast));
        assertTrue(catalog.definitions().get(southToEast).conflicts().contains(westToEast));
    }

    @Test
    void emptySnapshotProducesEmptyCatalog() {
        var catalog = RailwayRouteCatalog.discover(new CreateRailwayGraphSnapshotReader.Snapshot(List.of()));
        assertTrue(catalog.definitions().isEmpty());
        assertTrue(catalog.candidates().isEmpty());
    }
}
