package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import java.lang.reflect.Method;
import java.util.Optional;

/**
 * Optional bridge to Create: New Age's kinetic generator coil.
 *
 * The 1.21.1 generator exposes takeGeneratedEnergy() on its generator-coil
 * block entity. Calling this method drains the pending generation buffer, so
 * this adapter is explicitly a server-side transfer operation, not telemetry.
 * Returned values remain in New Age's native energy units; they are not watts.
 */
public final class NewAgeGeneratorAdapter {
    private static final String EXPECTED_PACKAGE =
            "org.antarcticgardens.cna.content.electricity.generation.coil";
    private static final String EXPECTED_CLASS = "GeneratorCoilBlockEntity";

    private NewAgeGeneratorAdapter() {
    }

    public static Optional<GeneratedEnergy> drainGeneratedEnergy(Object blockEntity) {
        if (blockEntity == null || !isNewAgeGenerator(blockEntity.getClass())) {
            return Optional.empty();
        }

        try {
            Method drain = blockEntity.getClass().getMethod("takeGeneratedEnergy");
            Object value = drain.invoke(blockEntity);
            if (!(value instanceof Number number)) {
                return Optional.empty();
            }
            long amount = number.longValue();
            if (amount < 0) {
                return Optional.empty();
            }
            return Optional.of(new GeneratedEnergy(amount));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            return Optional.empty();
        }
    }

    public static boolean isNewAgeGenerator(Class<?> type) {
        return type != null
                && EXPECTED_CLASS.equals(type.getSimpleName())
                && EXPECTED_PACKAGE.equals(type.getPackageName());
    }

    public record GeneratedEnergy(long nativeUnits) {
        public GeneratedEnergy {
            if (nativeUnits < 0) {
                throw new IllegalArgumentException("nativeUnits cannot be negative");
            }
        }
    }
}
