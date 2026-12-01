package com.nexlab.loconauticsadvanced.railway.integration;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Reads one complete train/track occupancy snapshot from Loconautics without
 * linking against its unstable implementation classes at compile time.
 *
 * The adapter deliberately fails the whole scan if any registered train
 * cannot be inspected. The caller must then keep the previous locks and let
 * the freshness gate reject route requests.
 */
public final class LoconauticsTrainSnapshotReader {
    private static final String REGISTRY =
            "com.lycoris.loconautics.trainphysics.state.SableTrainRegistry";

    private LoconauticsTrainSnapshotReader() {}

    public static Optional<Map<UUID, Set<String>>> readCompleteSnapshot() {
        try {
            Class<?> registry = Class.forName(REGISTRY);
            Object result = invokeStatic(registry, "all");
            if (!(result instanceof Collection<?> trains)) return Optional.empty();

            Map<UUID, Set<String>> snapshot = new HashMap<>();
            for (Object train : trains) {
                UUID trainId = (UUID) invoke(train, "id");
                Object car = invoke(train, "car");
                if (trainId == null || car == null) return Optional.empty();

                Set<String> sections = new HashSet<>();
                List<Object> rails = new ArrayList<>();
                Object mainRail = invoke(car, "carriage");
                if (mainRail != null) rails.add(mainRail);

                Object bogeysValue = invoke(car, "bogeys");
                if (!(bogeysValue instanceof Collection<?> bogeys)) return Optional.empty();
                for (Object bogey : bogeys) {
                    Object rail = invoke(bogey, "rail");
                    if (rail != null) rails.add(rail);
                }

                for (Object rail : rails) {
                    addPointSection(rail, "leading", sections);
                    addPointSection(rail, "trailing", sections);
                }

                // A train with no readable rail point may be between lifecycle
                // states, derailed, or unloaded. Do not treat it as clear.
                if (sections.isEmpty()) return Optional.empty();
                if (snapshot.putIfAbsent(trainId, Set.copyOf(sections)) != null) {
                    return Optional.empty();
                }
            }
            return Optional.of(Map.copyOf(snapshot));
        } catch (ReflectiveOperationException | RuntimeException exception) {
            return Optional.empty();
        }
    }

    private static void addPointSection(Object rail, String pointName, Set<String> sections)
            throws ReflectiveOperationException {
        Object point = invoke(rail, pointName);
        if (point == null) return;
        Object edge = readField(point, "edge");
        if (edge == null) return;
        Object node1 = readField(edge, "node1");
        Object node2 = readField(edge, "node2");
        if (node1 == null || node2 == null) return;
        String first = nodeKey(invoke(node1, "getLocation"));
        String second = nodeKey(invoke(node2, "getLocation"));
        if (first == null || second == null || first.equals(second)) return;
        String low = first.compareTo(second) <= 0 ? first : second;
        String high = first.compareTo(second) <= 0 ? second : first;
        sections.add(low + "<->" + high);
    }

    private static String nodeKey(Object trackNodeLocation) throws ReflectiveOperationException {
        if (trackNodeLocation == null) return null;
        Object dimension = readField(trackNodeLocation, "dimension");
        Object vector = invoke(trackNodeLocation, "getLocation");
        if (vector == null) return null;
        double x = number(readField(vector, "x"));
        double y = number(readField(vector, "y"));
        double z = number(readField(vector, "z"));
        return String.valueOf(dimension) + "@" + Double.toHexString(x) + ","
                + Double.toHexString(y) + "," + Double.toHexString(z);
    }

    private static double number(Object value) {
        if (value instanceof Number number) return number.doubleValue();
        throw new IllegalStateException("Expected numeric coordinate");
    }

    private static Object invokeStatic(Class<?> type, String name) throws ReflectiveOperationException {
        Method method = type.getMethod(name);
        return method.invoke(null);
    }

    private static Object invoke(Object target, String name) throws ReflectiveOperationException {
        if (target == null) return null;
        Method method = target.getClass().getMethod(name);
        return method.invoke(target);
    }

    private static Object readField(Object target, String name) throws ReflectiveOperationException {
        if (target == null) return null;
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }
}
