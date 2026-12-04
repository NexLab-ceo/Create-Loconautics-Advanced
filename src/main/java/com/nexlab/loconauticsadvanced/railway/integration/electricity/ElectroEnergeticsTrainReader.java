package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Reads Create: Electro Energetics train telemetry when its train extension is
 * present on a Loconautics train object. The bridge is deliberately read-only:
 * CEE owns its electrical simulation and pantograph lifecycle.
 */
public final class ElectroEnergeticsTrainReader {
    private static final String REGISTRY =
            "com.lycoris.loconautics.trainphysics.state.SableTrainRegistry";
    private static final String EXTENSION =
            "com.george_vi.electroenergetics.mixin_interfaces.ICEETrainExtension";

    private ElectroEnergeticsTrainReader() {
    }

    public static Optional<List<TrainElectricalReading>> readCompleteSnapshot() {
        try {
            ClassLoader loader = Thread.currentThread().getContextClassLoader();
            if (loader == null) {
                loader = ElectroEnergeticsTrainReader.class.getClassLoader();
            }
            Class<?> registry = Class.forName(REGISTRY, false, loader);
            Class<?> extension = Class.forName(EXTENSION, false, loader);
            Object result = registry.getMethod("all").invoke(null);
            if (!(result instanceof Iterable<?> trains)) {
                return Optional.empty();
            }

            List<TrainElectricalReading> readings = new ArrayList<>();
            for (Object train : trains) {
                if (train == null || !extension.isInstance(train)) {
                    // A mixed or unsupported registry must not be reported as a
                    // complete electrical snapshot.
                    return Optional.empty();
                }
                UUID trainId = (UUID) train.getClass().getMethod("id").invoke(train);
                Object data = extension.getMethod("getElectricTrainData").invoke(train);
                if (trainId == null || data == null) {
                    return Optional.empty();
                }

                double voltage = readDouble(data, "lastVoltage");
                double current = readDouble(data, "displayCurrent");
                double charge = readDouble(data, "accumulatorCharge");
                int accumulators = readInt(data, "accumulators");
                boolean creativeSource = readBoolean(data, "hasCreativeSource");
                if (!Double.isFinite(voltage) || !Double.isFinite(current)
                        || !Double.isFinite(charge) || charge < 0 || accumulators < 0) {
                    return Optional.empty();
                }

                readings.add(new TrainElectricalReading(
                        trainId, voltage, current, charge, accumulators, creativeSource
                ));
            }
            return Optional.of(List.copyOf(readings));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            return Optional.empty();
        }
    }

    private static double readDouble(Object target, String name) throws ReflectiveOperationException {
        Object value = readField(target, name);
        if (!(value instanceof Number number)) {
            throw new IllegalStateException("Missing numeric CEE train field: " + name);
        }
        return number.doubleValue();
    }

    private static int readInt(Object target, String name) throws ReflectiveOperationException {
        Object value = readField(target, name);
        if (!(value instanceof Number number)) {
            throw new IllegalStateException("Missing integer CEE train field: " + name);
        }
        return number.intValue();
    }

    private static boolean readBoolean(Object target, String name) throws ReflectiveOperationException {
        Object value = readField(target, name);
        if (!(value instanceof Boolean result)) {
            throw new IllegalStateException("Missing boolean CEE train field: " + name);
        }
        return result;
    }

    private static Object readField(Object target, String name) throws ReflectiveOperationException {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException ignored) {
                // Continue through the class hierarchy.
            }
        }
        throw new NoSuchFieldException(name);
    }

    public record TrainElectricalReading(
            UUID trainId,
            double voltage,
            double current,
            double accumulatorCharge,
            int accumulatorCount,
            boolean creativeSource
    ) {
    }
}
