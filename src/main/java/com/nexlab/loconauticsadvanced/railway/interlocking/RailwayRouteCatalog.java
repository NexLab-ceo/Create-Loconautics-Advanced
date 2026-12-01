package com.nexlab.loconauticsadvanced.railway.interlocking;

import com.nexlab.loconauticsadvanced.railway.integration.CreateRailwayGraphSnapshotReader;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Builds stable route definitions for every reachable signal-side pair.
 * Switch conflicts are derived from incompatible traversals of the same junction.
 * Shared track sections remain protected by RouteReservationManager's section locks.
 */
public final class RailwayRouteCatalog {
    private RailwayRouteCatalog() {}

    public static Catalog discover(CreateRailwayGraphSnapshotReader.Snapshot snapshot) {
        if (snapshot == null) return new Catalog(Map.of(), Map.of());

        Map<String, RailwayPathPlanner.CandidatePath> candidates = new HashMap<>();
        for (CreateRailwayGraphSnapshotReader.Graph graph : snapshot.graphs()) {
            List<CreateRailwayGraphSnapshotReader.Signal> signals = graph.signals();
            for (int i = 0; i < signals.size(); i++) {
                for (int j = 0; j < signals.size(); j++) {
                    if (i == j) continue;
                    var entry = signals.get(i);
                    var exit = signals.get(j);
                    for (boolean entryFirst : new boolean[]{true, false}) {
                        for (boolean exitFirst : new boolean[]{true, false}) {
                            var path = RailwayPathPlanner.findCandidate(snapshot, graph.id(),
                                    entry.id(), entryFirst, exit.id(), exitFirst);
                            if (path.isEmpty()) continue;
                            String id = routeId(graph.id(), entry.id(), entryFirst, exit.id(), exitFirst);
                            candidates.put(id, path.orElseThrow());
                        }
                    }
                }
            }
        }

        Map<String, Set<String>> conflicts = new HashMap<>();
        List<String> ids = new ArrayList<>(candidates.keySet());
        for (int i = 0; i < ids.size(); i++) {
            for (int j = i + 1; j < ids.size(); j++) {
                String firstId = ids.get(i);
                String secondId = ids.get(j);
                if (hasIncompatibleJunctionTraversal(candidates.get(firstId), candidates.get(secondId))) {
                    conflicts.computeIfAbsent(firstId, ignored -> new HashSet<>()).add(secondId);
                    conflicts.computeIfAbsent(secondId, ignored -> new HashSet<>()).add(firstId);
                }
            }
        }

        Map<String, RouteDefinition> definitions = new HashMap<>();
        candidates.forEach((id, path) -> definitions.put(id,
                new RouteDefinition(id, Set.copyOf(path.sections()), conflicts.getOrDefault(id, Set.of()))));
        return new Catalog(Map.copyOf(definitions), Map.copyOf(candidates));
    }

    private static boolean hasIncompatibleJunctionTraversal(
            RailwayPathPlanner.CandidatePath first,
            RailwayPathPlanner.CandidatePath second) {
        for (RailwayPathPlanner.JunctionTraversal a : first.junctionTraversals()) {
            for (RailwayPathPlanner.JunctionTraversal b : second.junctionTraversals()) {
                if (!a.node().equals(b.node())) continue;
                boolean samePair = (a.incomingSection().equals(b.incomingSection())
                        && a.outgoingSection().equals(b.outgoingSection()))
                        || (a.incomingSection().equals(b.outgoingSection())
                        && a.outgoingSection().equals(b.incomingSection()));
                if (!samePair) return true;
            }
        }
        return false;
    }

    public static String routeId(UUID graphId, UUID entrySignalId, boolean entryFirst,
                                 UUID exitSignalId, boolean exitFirst) {
        return graphId + ":" + entrySignalId + ":" + side(entryFirst)
                + ":" + exitSignalId + ":" + side(exitFirst);
    }

    private static String side(boolean first) {
        return first ? "first" : "second";
    }

    public record Catalog(Map<String, RouteDefinition> definitions,
                          Map<String, RailwayPathPlanner.CandidatePath> candidates) {
        public Catalog {
            definitions = Map.copyOf(definitions);
            candidates = Map.copyOf(candidates);
        }
    }
}
