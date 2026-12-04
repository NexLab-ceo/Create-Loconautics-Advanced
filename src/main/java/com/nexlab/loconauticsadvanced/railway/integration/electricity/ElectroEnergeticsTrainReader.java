package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Reads Create: Electro Energetics train telemetry when a supplied train object
 * exposes CEE's train extension. Loconautics/Sable train wrappers are not
 * assumed to be Create Train instances.
 */
public final class ElectroEnergeticsTrainReader {
    private static final String REGISTRY =
            "com.lycoris.loconautics.trainphysics.state.SableTrainRegistry";
    private static final String EXTENSION =
            "com.george_vi.electroenergetics.mixin_interfaces.ICEETrainExtension";

    private ElectroEnergeticsTrainReader() {
    }

    /**
     * Reads one object only if it really implements CEE's mixin interface.
     * Callers may pass a Create Train extracted from a Loconautics wrapper.
     */
    public static Optional<TrainElectricalReading> readTrain(Object train) {
        if (train == null) {
            return Optional.empty();
        }
        try {
            ClassLoader loader = train.getClass().getClassLoader();
            if (loader == null) {
                loader = ElectroEnergeticsTrainReader.class.getClassLoader();
            }
            Class<?> extension = Class.forName(EXTENSION, false, loader);
            if (!extension.isInstance(train)) {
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

            return Optional.of(new TrainElectricalReading(
                    trainId, voltage, current, charge, accumulators, creativeSource
            ));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            return Optional.empty();
        }
    }

    /**
     * Convenience scan for the Sable registry. A failed or incompatible entry
     * invalidates the whole snapshot; it is never silently skipped.
     */
    public static Optional<List<TrainElectricalReading>> readCompleteSnapshot() {
        try {
            ClassLoader loader = Thread.currentThread().getContextClassLoader();
            if (loader == null) {
                loader = ElectroEnergeticsTrainReader.class.getClassLoader();
            }
            Class<?> registry = Class.forName(REGISTRY, false, loader);
            Object result = registry.getMethod("all").invoke(null);
            if (!(result instanceof Iterable<?> trains)) {
                return Optional.empty();
            }

            List<TrainElectricalReading> readings = new ArrayList<>();
            for (Object train : trains) {
                Optional<TrainElectricalReading> reading = readTrain(train);
                if (reading.isEmpty()) {
                    return Optional.empty();
                }
                readings.add(reading.get());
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
