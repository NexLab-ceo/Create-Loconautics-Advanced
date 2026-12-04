package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ExternalElectricityIntegrationTest {
    @Test
    void rejectsNonFiniteMeasurements() {
        assertThrows(IllegalArgumentException.class, () -> new ExternalElectricitySample(
                "powergrid", "terminal-0", Double.NaN, 1, 1,
                ExternalElectricitySample.Unit.VOLT_AMPERE, 10
        ));
    }

    @Test
    void rejectsNegativeServerTick() {
        assertThrows(IllegalArgumentException.class, () -> new ExternalElectricitySample(
                "powergrid", "terminal-0", 120, 4, 480,
                ExternalElectricitySample.Unit.VOLT_AMPERE, -1
        ));
    }

    @Test
    void preservesProviderNativeUnits() {
        ExternalElectricitySample sample = new ExternalElectricitySample(
                "create_new_age", "generator-1", 0, 0, 240,
                ExternalElectricitySample.Unit.NEW_AGE_ENERGY_UNIT, 42
        );

        assertEquals(ExternalElectricitySample.Unit.NEW_AGE_ENERGY_UNIT, sample.unit());
        assertEquals(240, sample.power());
        assertEquals(42, sample.sampledAtTick());
    }

    @Test
    void newAgeAdapterOnlyAcceptsItsGeneratorCoilType() {
        assertTrue(NewAgeGeneratorAdapter.isNewAgeGenerator(
                org.antarcticgardens.cna.content.electricity.generation.coil.GeneratorCoilBlockEntity.class
        ));
        assertFalse(NewAgeGeneratorAdapter.isNewAgeGenerator(String.class));
    }
}
