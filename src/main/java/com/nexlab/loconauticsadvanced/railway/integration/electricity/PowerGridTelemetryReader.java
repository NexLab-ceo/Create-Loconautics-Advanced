package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Optional, reflection-only bridge to Create: Power Grid.
 *
 * Reads the solved voltage/current at the external terminals of a Power Grid
 * electric block entity. It never loads Power Grid classes unless the mod is
 * present, and it does not mutate or join the external electrical network.
 */
public final class PowerGridTelemetryReader {
    private static final String BEHAVIOUR_CLASS =
            "org.patryk3211.powergrid.electricity.base.ElectricBehaviour";

    private PowerGridTelemetryReader() {
    }

    public static Optional<List<TerminalReading>> read(Object blockEntity) {
        if (blockEntity == null) {
            return Optional.empty();
        }

        try {
            Class<?> behaviourClass = Class.forName(BEHAVIOUR_CLASS, false,
                    blockEntity.getClass().getClassLoader());
            Field typeField = behaviourClass.getField("TYPE");
            Object behaviourType = typeField.get(null);
            Object behaviour = findBehaviour(blockEntity, behaviourType);
            if (behaviour == null) {
                return Optional.empty();
            }

            Object terminals = behaviourClass.getMethod("getExternalNodes").invoke(behaviour);
            if (!(terminals instanceof Iterable<?> iterable)) {
                return Optional.empty();
            }

            List<TerminalReading> readings = new ArrayList<>();
            for (Object terminal : iterable) {
                if (terminal == null) {
                    return Optional.empty();
                }
                double voltage = readNumber(terminal, "getVoltage");
                if (!Double.isFinite(voltage)) {
                    return Optional.empty();
                }
                // Power Grid's external OwnedFloatingNode exposes voltage,
                // but its inherited current accessor is not a terminal-current
                // measurement. Do not invent current or wattage here.
                readings.add(new TerminalReading(readings.size(), voltage));
            }
            return readings.isEmpty() ? Optional.empty() : Optional.of(List.copyOf(readings));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            return Optional.empty();
        }
    }

    private static Object findBehaviour(Object blockEntity, Object behaviourType)
            throws ReflectiveOperationException {
        for (Class<?> type = blockEntity.getClass(); type != null; type = type.getSuperclass()) {
            for (Method method : type.getMethods()) {
                if (!method.getName().equals("getBehaviour") || method.getParameterCount() != 1) {
                    continue;
                }
                if (method.getParameterTypes()[0].isInstance(behaviourType)) {
                    return method.invoke(blockEntity, behaviourType);
                }
            }
        }
        return null;
    }

    private static double readNumber(Object target, String methodName) throws ReflectiveOperationException {
        Object value = target.getClass().getMethod(methodName).invoke(target);
        if (!(value instanceof Number number)) {
            throw new IllegalStateException("Power Grid terminal returned a non-numeric value");
        }
        return number.doubleValue();
    }

    public record TerminalReading(int terminal, double voltage) {
    }
}
