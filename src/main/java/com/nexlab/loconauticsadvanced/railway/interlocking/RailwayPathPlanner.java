package com.nexlab.loconauticsadvanced.railway.interlocking;

import com.nexlab.loconauticsadvanced.railway.integration.CreateRailwayGraphSnapshotReader;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Builds deterministic candidate paths between selected Create signal sides.
 *
 * The planner is read-only. Junction traversal metadata identifies alternative
 * branches that a later switch-locking layer must protect before a route is granted.
 */
public final class RailwayPathPlanner {
    private RailwayPathPlanner() {}

    public static Optional<CandidatePath> findCandidate(
            CreateRailwayGraphSnapshotReader.Snapshot snapshot,
            UUID graphId,
            UUID entrySignalId,
            boolean entryFirstSide,
            UUID exitSignalId,
            boolean exitFirstSide) {
        if (snapshot == null || graphId == null || entrySignalId == null || exitSignalId == null
                || entrySignalId.equals(exitSignalId)) {
            return Optional.empty();
        }

        CreateRailwayGraphSnapshotReader.Graph graph = snapshot.graphs().stream()
                .filter(candidate -> graphId.equals(candidate.id()))
                .findFirst().orElse(null);
        if (graph == null) return Optional.empty();

        CreateRailwayGraphSnapshotReader.Signal entry = findSignal(graph, entrySignalId);
        CreateRailwayGraphSnapshotReader.Signal exit = findSignal(graph, exitSignalId);
        if (entry == null || exit == null) return Optional.empty();

        Map<String, CreateRailwayGraphSnapshotReader.Edge> edgesById = new HashMap<>();
        Map<String, List<CreateRailwayGraphSnapshotReader.Edge>> adjacency = new HashMap<>();
        for (CreateRailwayGraphSnapshotReader.Edge edge : graph.edges()) {
            if (edge == null || edge.sectionId() == null || edge.firstNode() == null
                    || edge.secondNode() == null || edge.firstNode().equals(edge.secondNode())
                    || edgesById.putIfAbsent(edge.sectionId(), edge) != null) {
                return Optional.empty();
            }
            adjacency.computeIfAbsent(edge.firstNode(), ignored -> new ArrayList<>()).add(edge);
            adjacency.computeIfAbsent(edge.secondNode(), ignored -> new ArrayList<>()).add(edge);
        }
        adjacency.values().forEach(edges -> edges.sort(Comparator.comparing(
                CreateRailwayGraphSnapshotReader.Edge::sectionId)));

        if (!edgesById.containsKey(entry.sectionId()) || !edgesById.containsKey(exit.sectionId())) {
            return Optional.empty();
        }
        if (sideBlocks(entry, entryFirstSide).isEmpty()
                || sideBlocks(exit, exitFirstSide).isEmpty()) return Optional.empty();

        String start = sideNode(entry, entryFirstSide);
        String target = sideNode(exit, exitFirstSide);
        if (start == null || target == null || start.equals(target)
                || !graph.nodes().contains(start) || !graph.nodes().contains(target)) {
            return Optional.empty();
        }

        ArrayDeque<String> queue = new ArrayDeque<>();
        Map<String, Previous> previous = new HashMap<>();
        Set<String> visited = new HashSet<>();
        queue.add(start);
        visited.add(start);
        while (!queue.isEmpty() && !visited.contains(target)) {
            String current = queue.removeFirst();
            for (CreateRailwayGraphSnapshotReader.Edge edge : adjacency.getOrDefault(current, List.of())) {
                String next = edge.firstNode().equals(current) ? edge.secondNode() : edge.firstNode();
                if (visited.add(next)) {
                    previous.put(next, new Previous(current, edge));
                    queue.addLast(next);
                }
            }
        }
        if (!visited.contains(target)) return Optional.empty();

        List<CreateRailwayGraphSnapshotReader.Edge> pathEdges = new ArrayList<>();
        List<String> pathNodes = new ArrayList<>();
        String cursor = target;
        pathNodes.add(cursor);
        while (!cursor.equals(start)) {
            Previous step = previous.get(cursor);
            if (step == null) return Optional.empty();
            pathEdges.add(step.edge());
            cursor = step.node();
            pathNodes.add(cursor);
        }
        java.util.Collections.reverse(pathEdges);
        java.util.Collections.reverse(pathNodes);

        List<String> sections = new ArrayList<>();
        sections.add(entry.sectionId());
        pathEdges.stream().map(CreateRailwayGraphSnapshotReader.Edge::sectionId).forEach(sections::add);
        sections.add(exit.sectionId());

        List<JunctionTraversal> junctions = new ArrayList<>();
        for (int i = 1; i < pathNodes.size() - 1; i++) {
            String node = pathNodes.get(i);
            List<CreateRailwayGraphSnapshotReader.Edge> incident = adjacency.getOrDefault(node, List.of());
            if (incident.size() <= 2) continue;
            String incoming = pathEdges.get(i - 1).sectionId();
            String outgoing = pathEdges.get(i).sectionId();
            Set<String> alternatives = new LinkedHashSet<>();
            for (CreateRailwayGraphSnapshotReader.Edge edge : incident) {
                if (!edge.sectionId().equals(incoming) && !edge.sectionId().equals(outgoing)) {
                    alternatives.add(edge.sectionId());
                }
            }
            junctions.add(new JunctionTraversal(node, incoming, outgoing, Set.copyOf(alternatives)));
        }

        return Optional.of(new CandidatePath(graphId, entrySignalId, exitSignalId,
                List.copyOf(new LinkedHashSet<>(sections)), List.copyOf(pathNodes), List.copyOf(junctions)));
    }

    private static CreateRailwayGraphSnapshotReader.Signal findSignal(
            CreateRailwayGraphSnapshotReader.Graph graph, UUID id) {
        return graph.signals().stream().filter(signal -> id.equals(signal.id())).findFirst().orElse(null);
    }

    private static Set<String> sideBlocks(CreateRailwayGraphSnapshotReader.Signal signal, boolean firstSide) {
        return firstSide ? signal.firstSideBlocks() : signal.secondSideBlocks();
    }

    private static String sideNode(CreateRailwayGraphSnapshotReader.Signal signal, boolean firstSide) {
        // Create stores the primary signal side against edgeLocation.second.
        return firstSide ? signal.secondNode() : signal.firstNode();
    }

    private record Previous(String node, CreateRailwayGraphSnapshotReader.Edge edge) {}

    public record JunctionTraversal(String node, String incomingSection, String outgoingSection,
                                    Set<String> alternativeSections) {
        public JunctionTraversal {
            alternativeSections = Set.copyOf(alternativeSections);
        }
    }

    public record CandidatePath(UUID graphId, UUID entrySignalId, UUID exitSignalId,
                                List<String> sections, List<String> nodes,
                                List<JunctionTraversal> junctionTraversals) {
        public CandidatePath {
            sections = List.copyOf(sections);
            nodes = List.copyOf(nodes);
            junctionTraversals = List.copyOf(junctionTraversals);
        }
    }
}
