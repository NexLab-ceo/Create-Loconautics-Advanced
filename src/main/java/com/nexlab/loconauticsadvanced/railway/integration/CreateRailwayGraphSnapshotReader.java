package com.nexlab.loconauticsadvanced.railway.integration;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Fail-closed read-only adapter for Create's server railway graph.
 *
 * It exposes graph topology and signal boundaries as immutable Java records.
 * It never mutates Create's graph, signal groups, or signal states.
 */
public final class CreateRailwayGraphSnapshotReader {
    private static final String RAILWAYS_FIELD = "RAILWAYS";

    private CreateRailwayGraphSnapshotReader() {}

    public static Optional<Snapshot> readSnapshot() {
        try {
            Class<?> create = Class.forName("com.simibubi.create.Create");
            Object railways = readField(create, null, RAILWAYS_FIELD);
            Object networks = readField(railways, "trackNetworks");
            if (!(networks instanceof Map<?, ?> graphMap)) return Optional.empty();

            List<Graph> graphs = new ArrayList<>();
            for (Object graph : graphMap.values()) {
                UUID graphId = (UUID) readField(graph, "id");
                Object nodesValue = invoke(graph, "getNodes");
                if (!(nodesValue instanceof Collection<?> nodeLocations)) return Optional.empty();

                Set<String> nodes = new HashSet<>();
                for (Object location : nodeLocations) {
                    String key = nodeKey(location);
                    if (key == null) return Optional.empty();
                    nodes.add(key);
                }

                Object connectionsValue = readField(graph, "connectionsByNode");
                if (!(connectionsValue instanceof Map<?, ?> connections)) return Optional.empty();
                List<Edge> edges = new ArrayList<>();
                Set<String> seen = new HashSet<>();
                for (Object rawEdges : connections.values()) {
                    if (!(rawEdges instanceof Map<?, ?> outgoing)) return Optional.empty();
                    for (Object rawEdge : outgoing.values()) {
                        Object first = readField(rawEdge, "node1");
                        Object second = readField(rawEdge, "node2");
                        String a = nodeKey(invoke(first, "getLocation"));
                        String b = nodeKey(invoke(second, "getLocation"));
                        if (a == null || b == null || a.equals(b)) return Optional.empty();
                        String section = sectionKey(a, b);
                        if (seen.add(section)) {
                            edges.add(new Edge(section, a, b,
                                    Boolean.TRUE.equals(invoke(rawEdge, "isTurn"))));
                        }
                    }
                }

                List<Signal> signals = readSignals(graph);
                if (signals == null) return Optional.empty();
                graphs.add(new Graph(graphId, Set.copyOf(nodes), List.copyOf(edges), List.copyOf(signals)));
            }
            return Optional.of(new Snapshot(List.copyOf(graphs)));
        } catch (ReflectiveOperationException | RuntimeException exception) {
            return Optional.empty();
        }
    }

    private static List<Signal> readSignals(Object graph) throws ReflectiveOperationException {
        Object storage = readField(graph, "edgePoints");
        Object byTypeValue = readField(storage, "pointsByType");
        if (!(byTypeValue instanceof Map<?, ?> byType)) return null;
        List<Signal> result = new ArrayList<>();
        for (Map.Entry<?, ?> typeEntry : byType.entrySet()) {
            Object type = typeEntry.getKey();
            Object typeId = invoke(type, "getId");
            if (typeId == null || !typeId.toString().endsWith(":signal")) continue;
            if (!(typeEntry.getValue() instanceof Map<?, ?> signalMap)) return null;
            for (Object point : signalMap.values()) {
                UUID id = (UUID) invoke(point, "getId");
                Object edgeLocation = readField(point, "edgeLocation");
                Object firstLocation = invoke(edgeLocation, "getFirst");
                Object secondLocation = invoke(edgeLocation, "getSecond");
                String first = nodeKey(firstLocation);
                String second = nodeKey(secondLocation);
                if (id == null || first == null || second == null) return null;

                Object blocks = readField(point, "blockEntities");
                Object firstBlocks = invoke(blocks, "getFirst");
                Object secondBlocks = invoke(blocks, "getSecond");
                if (!(firstBlocks instanceof Map<?, ?> firstMap)
                        || !(secondBlocks instanceof Map<?, ?> secondMap)) return null;
                Set<String> firstPositions = blockPositions(firstMap.keySet());
                Set<String> secondPositions = blockPositions(secondMap.keySet());
                if (firstPositions == null || secondPositions == null) return null;

                Object types = readField(point, "types");
                Object firstType = invoke(types, "getFirst");
                Object secondType = invoke(types, "getSecond");
                result.add(new Signal(id, sectionKey(first, second), first, second,
                        number(readField(point, "position")),
                        Set.copyOf(firstPositions), Set.copyOf(secondPositions),
                        String.valueOf(firstType), String.valueOf(secondType)));
            }
        }
        return result;
    }

    private static Set<String> blockPositions(Collection<?> positions) throws ReflectiveOperationException {
        Set<String> result = new HashSet<>();
        for (Object pos : positions) {
            int x = ((Number) invoke(pos, "getX")).intValue();
            int y = ((Number) invoke(pos, "getY")).intValue();
            int z = ((Number) invoke(pos, "getZ")).intValue();
            result.add(x + "," + y + "," + z);
        }
        return result;
    }

    private static String nodeKey(Object location) throws ReflectiveOperationException {
        if (location == null) return null;
        Object dimension = readField(location, "dimension");
        Object vector = invoke(location, "getLocation");
        if (dimension == null || vector == null) return null;
        double x = number(readField(vector, "x"));
        double y = number(readField(vector, "y"));
        double z = number(readField(vector, "z"));
        return dimension + "@" + Double.toHexString(x) + ","
                + Double.toHexString(y) + "," + Double.toHexString(z);
    }

    private static String sectionKey(String a, String b) {
        return a.compareTo(b) <= 0 ? a + "<->" + b : b + "<->" + a;
    }

    private static double number(Object value) {
        if (value instanceof Number n) return n.doubleValue();
        throw new IllegalStateException("Expected numeric value");
    }

    private static Object invoke(Object target, String name) throws ReflectiveOperationException {
        if (target == null) return null;
        Method method = target.getClass().getMethod(name);
        return method.invoke(target);
    }

    private static Object readField(Object target, String name) throws ReflectiveOperationException {
        return readField(target.getClass(), target, name);
    }

    private static Object readField(Class<?> type, Object target, String name) throws ReflectiveOperationException {
        Class<?> current = type;
        while (current != null) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }

    public record Snapshot(List<Graph> graphs) {}
    public record Graph(UUID id, Set<String> nodes, List<Edge> edges, List<Signal> signals) {}
    public record Edge(String sectionId, String firstNode, String secondNode, boolean curved) {}
    public record Signal(UUID id, String sectionId, String firstNode, String secondNode, double position,
                         Set<String> firstSideBlocks, Set<String> secondSideBlocks,
                         String firstSideType, String secondSideType) {}
}
