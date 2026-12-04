package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import java.util.Objects;

/**
 * Uses Power Grid terminal voltage as a compatibility interlock only.
 * Power Grid external floating terminals do not expose measured current, so
 * this guard never infers available power or energy from voltage alone.
 */
public final class PowerGridVoltageGuard {
    public enum Status {
        MATCH,
        MISMATCH,
        NO_TELEMETRY
    }

    public record Decision(Status status, double expectedVoltage, Double observedVoltage) {
        public Decision {
            Objects.requireNonNull(status, "status");
        }

        public boolean compatible() {
            return status == Status.MATCH;
        }
    }

    public Decision inspect(Object blockEntity, double expectedVoltage, double toleranceFraction) {
        if (!Double.isFinite(expectedVoltage) || expectedVoltage <= 0
                || !Double.isFinite(toleranceFraction) || toleranceFraction < 0
                || toleranceFraction > 1) {
            throw new IllegalArgumentException("Invalid Power Grid voltage guard settings");
        }

        var terminals = PowerGridTelemetryReader.read(blockEntity);
        if (terminals.isEmpty()) {
            return new Decision(Status.NO_TELEMETRY, expectedVoltage, null);
        }

        double tolerance = Math.max(1.0, expectedVoltage * toleranceFraction);
        Double nearest = null;
        boolean allMatch = true;
        for (PowerGridTelemetryReader.TerminalReading terminal : terminals.get()) {
            double observed = terminal.voltage();
            if (nearest == null || Math.abs(observed - expectedVoltage) < Math.abs(nearest - expectedVoltage)) {
                nearest = observed;
            }
            if (Math.abs(observed - expectedVoltage) > tolerance) {
                allMatch = false;
            }
        }
        return new Decision(allMatch ? Status.MATCH : Status.MISMATCH, expectedVoltage, nearest);
    }
}
