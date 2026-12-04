package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import net.neoforged.fml.ModList;

import java.util.List;
import java.util.Optional;

/**
 * Central entry point for optional electricity integrations.
 *
 * Call only from the logical server thread. Provider-native readings are kept
 * separate; callers must opt into an explicit conversion before feeding them
 * into ElectricPowerNetwork.
 */
public final class ElectricityIntegrationService {
    private static final PowerGridProvider POWER_GRID = new PowerGridProvider();
    private static final ElectroEnergeticsProvider ELECTRO_ENERGETICS = new ElectroEnergeticsProvider();

    private ElectricityIntegrationService() {
    }

    public static Optional<List<ExternalElectricitySample>> samplePowerGridTerminals(
            Object blockEntity, long serverTick) {
        if (!ModList.get().isLoaded("powergrid")) {
            return Optional.empty();
        }
        return POWER_GRID.samples(blockEntity, serverTick);
    }

    public static Optional<ExternalElectricitySample> samplePowerGrid(Object blockEntity, long serverTick) {
        if (!ModList.get().isLoaded("powergrid")) {
            return Optional.empty();
        }
        return POWER_GRID.sample(blockEntity, serverTick);
    }

    public static Optional<ExternalElectricitySample> sampleElectroEnergeticsTrain(
            Object train, long serverTick) {
        if (!ModList.get().isLoaded("electroenergetics")) {
            return Optional.empty();
        }
        return ELECTRO_ENERGETICS.sample(train, serverTick);
    }

    /**
     * Drains one New Age generator's pending native energy buffer.
     * This is intentionally a separate mutating operation, not a telemetry read.
     */
    public static Optional<NewAgeGeneratorAdapter.GeneratedEnergy> drainNewAgeGenerator(Object blockEntity) {
        if (!ModList.get().isLoaded("create_new_age")) {
            return Optional.empty();
        }
        return NewAgeGeneratorAdapter.drainGeneratedEnergy(blockEntity);
    }
}
