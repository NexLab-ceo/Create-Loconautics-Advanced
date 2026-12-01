package com.nexlab.loconauticsadvanced.railway.interlocking;

import com.nexlab.loconauticsadvanced.railway.integration.CreateRailwayGraphSnapshotReader;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RailwayPathPlannerTest {
    @Test
    void findsDeterministicPathBetweenSelectedSignalSides() {
        UUID graphId = UUID.randomUUID();
        UUID entryId = UUID.randomUUID();
        UUID exitId = UUID.randomUUID();
        var edges = List.of(
                new CreateRailwayGraphSnapshotReader.Edge("S-A", "S", "A", false),
                new CreateRailwayGraphSnapshotReader.Edge("A-B", "A", "B", false),
                new CreateRailwayGraphSnapshotReader.Edge("B-C", "B", "C", false),
                new CreateRailwayGraphSnapshotReader.Edge("B-D", "B", "D", true),
                new CreateRailwayGraphSnapshotReader.Edge("C-E", "C", "E", false));
        var entry = new CreateRailwayGraphSnapshotReader.Signal(
                entryId, "S-A", "S", "A", 2.0, Set.of("1,2,3"), Set.of(), "ENTRY_SIGNAL", "ENTRY_SIGNAL");
        var exit = new CreateRailwayGraphSnapshotReader.Signal(
                exitId, "C-E", "C", "E", 4.0, Set.of(), Set.of("8,2,3"), "ENTRY_SIGNAL", "ENTRY_SIGNAL");
        var graph = new CreateRailwayGraphSnapshotReader.Graph(
                graphId, Set.of("S", "A", "B", "C", "D", "E"), edges, List.of(entry, exit));
        var snapshot = new CreateRailwayGraphSnapshotReader.Snapshot(List.of(graph));

        var candidate = RailwayPathPlanner.findCandidate(snapshot, graphId, entryId, true, exitId, false);

        assertTrue(candidate.isPresent());
        assertEquals(List.of("S-A", "A-B", "B-C", "C-E"), candidate.orElseThrow().sections());
        assertEquals(List.of("A", "B", "C"), candidate.orElseThrow().nodes());
        assertEquals(Set.of("B"), candidate.orElseThrow().junctionNodes());
    }

    @Test
    void rejectsUnknownSignalsAndDisconnectedRoutes() {
        UUID graphId = UUID.randomUUID();
        UUID entryId = UUID.randomUUID();
        UUID exitId = UUID.randomUUID();
        var entry = new CreateRailwayGraphSnapshotReader.Signal(
                entryId, "A-B", "A", "B", 1.0, Set.of("1,0,0"), Set.of(), "ENTRY_SIGNAL", "ENTRY_SIGNAL");
        var exit = new CreateRailwayGraphSnapshotReader.Signal(
                exitId, "Y-Z", "Y", "Z", 1.0, Set.of(), Set.of("9,0,0"), "ENTRY_SIGNAL", "ENTRY_SIGNAL");
        var graph = new CreateRailwayGraphSnapshotReader.Graph(
                graphId, Set.of("A", "B", "Y", "Z"),
                List.of(new CreateRailwayGraphSnapshotReader.Edge("A-B", "A", "B", false),\n                        new CreateRailwayGraphSnapshotReader.Edge("Y-Z", "Y", "Z", false)),
                List.of(entry, exit));
        var snapshot = new CreateRailwayGraphSnapshotReader.Snapshot(List.of(graph));

        assertTrue(RailwayPathPlanner.findCandidate(snapshot, graphId, entryId, true, exitId, false).isEmpty());
        assertTrue(RailwayPathPlanner.findCandidate(snapshot, graphId, entryId, true, UUID.randomUUID(), false).isEmpty());
    }
}
