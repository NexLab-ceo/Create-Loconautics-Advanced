package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import java.util.Optional;

/**
 * Narrow server-side boundary for optional electrical simulation providers.
 * Implementations must preserve provider-native units and fail closed.
 */
public interface ExternalElectricityProvider {
    String providerId();

    Optional<ExternalElectricitySample> sample(Object source, long serverTick);
}
