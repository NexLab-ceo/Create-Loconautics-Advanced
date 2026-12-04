package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import org.antarcticgardens.cna.content.electricity.generation.coil.GeneratorCoilBlockEntity;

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
    void nativeEnergyConversionRoundsDownAndCapsOutput() {
        NativeEnergyConverter converter = new NativeEnergyConverter(
                ExternalElectricitySample.Unit.NEW_AGE_ENERGY_UNIT,
                ExternalElectricitySample.Unit.RAILWAY_POWER_UNIT,
                2, 3, 100
        );

        assertEquals(6, converter.convert(10,
                ExternalElectricitySample.Unit.NEW_AGE_ENERGY_UNIT).orElseThrow());
        assertEquals(100, converter.convert(1000,
                ExternalElectricitySample.Unit.NEW_AGE_ENERGY_UNIT).orElseThrow());
        assertTrue(converter.convert(10,
                ExternalElectricitySample.Unit.VOLT_AMPERE).isEmpty());
    }

    @Test
    void nativeEnergyConversionRejectsInvalidRatios() {
        assertThrows(IllegalArgumentException.class, () -> new NativeEnergyConverter(
                ExternalElectricitySample.Unit.NEW_AGE_ENERGY_UNIT,
                ExternalElectricitySample.Unit.RAILWAY_POWER_UNIT,
                0, 1, 100
        ));
    }

    @Test
    void newAgeAdapterDrainsGeneratorOutputInNativeUnits() {
        GeneratorCoilBlockEntity generator = new GeneratorCoilBlockEntity(875);

        var output = NewAgeGeneratorAdapter.drainGeneratedEnergy(generator).orElseThrow();

        assertEquals(875, output.nativeUnits());
        assertEquals(0, generator.takeGeneratedEnergy());
    }

    @Test
    void newAgeAdapterRejectsUnrelatedBlockEntityTypes() {
        assertFalse(NewAgeGeneratorAdapter.isNewAgeGenerator(String.class));
        assertFalse(NewAgeGeneratorAdapter.isNewAgeGenerator(null));
    }
}
