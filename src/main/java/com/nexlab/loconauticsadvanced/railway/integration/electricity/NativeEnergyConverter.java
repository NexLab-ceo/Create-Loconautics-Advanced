package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import java.math.BigInteger;
import java.util.Objects;

/**
 * Explicit, loss-aware conversion from provider-native integer units to the
 * railway network's configured power units. No implicit default ratio exists.
 */
public record NativeEnergyConverter(
        ExternalElectricitySample.Unit sourceUnit,
        ExternalElectricitySample.Unit targetUnit,
        long numerator,
        long denominator,
        long maximumOutput
) {
    public NativeEnergyConverter {
        Objects.requireNonNull(sourceUnit, "sourceUnit");
        Objects.requireNonNull(targetUnit, "targetUnit");
        if (numerator <= 0 || denominator <= 0 || maximumOutput < 0) {
            throw new IllegalArgumentException("Invalid energy conversion ratio or limit");
        }
    }

    /**
     * Converts by floor division so rounding never creates energy.
     * Returns empty when the input unit does not match this converter.
     */
    public java.util.OptionalLong convert(long input, ExternalElectricitySample.Unit actualUnit) {
        if (input < 0) {
            throw new IllegalArgumentException("input cannot be negative");
        }
        if (actualUnit != sourceUnit) {
            return java.util.OptionalLong.empty();
        }
        BigInteger scaled = BigInteger.valueOf(input).multiply(BigInteger.valueOf(numerator));
        BigInteger converted = scaled.divide(BigInteger.valueOf(denominator));
        BigInteger capped = converted.min(BigInteger.valueOf(maximumOutput));
        if (capped.compareTo(BigInteger.valueOf(Long.MAX_VALUE)) > 0) {
            return java.util.OptionalLong.of(maximumOutput);
        }
        return java.util.OptionalLong.of(capped.longValueExact());
    }

    public ExternalElectricitySample.Unit outputUnit() {
        return targetUnit;
    }
}
