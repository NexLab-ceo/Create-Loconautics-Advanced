package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import java.util.Objects;

/**
 * A measurement in the native units of an external electricity simulation.
 * Current and power are nullable because some providers expose voltage only.
 * Values from different providers must not be added without an explicit
 * conversion model.
 */
public record ExternalElectricitySample(
        String provider,
        String sourceId,
        double voltage,
        Double current,
        Double power,
        Unit unit,
        long sampledAtTick
) {
    public ExternalElectricitySample {
        provider = requireText(provider, "provider");
        sourceId = requireText(sourceId, "sourceId");
        Objects.requireNonNull(unit, "unit");
        if (!Double.isFinite(voltage)
                || (current != null && !Double.isFinite(current))
                || (power != null && !Double.isFinite(power))) {
            throw new IllegalArgumentException("Electrical measurements must be finite");
        }
        if (power != null && current == null) {
            throw new IllegalArgumentException("Power cannot be supplied without a current measurement");
        }
        if (sampledAtTick < 0) {
            throw new IllegalArgumentException("sampledAtTick cannot be negative");
        }
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field);
        if (value.isBlank()) {
            throw new IllegalArgumentException(field + " cannot be blank");
        }
        return value;
    }

    public enum Unit {
        VOLT_AMPERE,
        NEW_AGE_ENERGY_UNIT,
        RAILWAY_POWER_UNIT,
        PROVIDER_NATIVE
    }
}
