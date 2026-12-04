package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import org.antarcticgardens.cna.content.electricity.generation.coil.GeneratorCoilBlockEntity;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;

class ExternalElectricityIntegrationTest {
    @Test
    void rejectsNonFiniteMeasurements() {
        assertThrows(IllegalArgumentException.class, () -> new ExternalElectricitySample(
                "powergrid", "terminal-0", Double.NaN, 1.0, 1.0,
                ExternalElectricitySample.Unit.VOLT_AMPERE, 10
        ));
    }

    @Test
    void rejectsNegativeServerTick() {
        assertThrows(IllegalArgumentException.class, () -> new ExternalElectricitySample(
                "powergrid", "terminal-0", 120, 4.0, 480.0,
                ExternalElectricitySample.Unit.VOLT_AMPERE, -1
        ));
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
    void powerGridAdapterReadsAllExternalTerminals() {
        ElectricBehaviour behaviour = new ElectricBehaviour(java.util.List.of(
                new ElectricBehaviour.Terminal(240),
                new ElectricBehaviour.Terminal(120)
        ));
        PowerGridBlockEntityFixture blockEntity = new PowerGridBlockEntityFixture(behaviour);

        var readings = new PowerGridProvider().samples(blockEntity, 80).orElseThrow();

        assertEquals(2, readings.size());
        assertEquals(240, readings.get(0).voltage());
        assertEquals(120, readings.get(1).voltage());
        assertNull(readings.get(0).current());
        assertNull(readings.get(0).power());
        assertEquals(ExternalElectricitySample.Unit.PROVIDER_NATIVE, readings.get(0).unit());
    }

    @Test
    void powerGridVoltageGuardChecksToleranceWithoutInventingPower() {
        ElectricBehaviour behaviour = new ElectricBehaviour(java.util.List.of(
                new ElectricBehaviour.Terminal(24_900)
        ));
        PowerGridVoltageGuard guard = new PowerGridVoltageGuard();

        assertEquals(PowerGridVoltageGuard.Status.MATCH,
                guard.inspect(new PowerGridBlockEntityFixture(behaviour), 25_000, 0.01).status());
        assertEquals(PowerGridVoltageGuard.Status.MISMATCH,
                guard.inspect(new PowerGridBlockEntityFixture(behaviour), 30_000, 0.01).status());
        ElectricBehaviour mixedVoltages = new ElectricBehaviour(java.util.List.of(
                new ElectricBehaviour.Terminal(25_000), new ElectricBehaviour.Terminal(0)
        ));
        assertEquals(PowerGridVoltageGuard.Status.MISMATCH,
                guard.inspect(new PowerGridBlockEntityFixture(mixedVoltages), 25_000, 0.01).status());
        assertEquals(PowerGridVoltageGuard.Status.NO_TELEMETRY,
                guard.inspect(null, 25_000, 0.01).status());
    }

    @Test
    void electroEnergeticsAdapterReadsOnlyCompatibleTrainObjects() {
        UUID id = UUID.fromString("00000000-0000-0000-0000-000000000123");
        ExternalTrainFixture train = new ExternalTrainFixture(id, 25000, 12.5, 400, 2);

        var reading = ElectroEnergeticsTrainReader.readTrain(train).orElseThrow();

        assertEquals(id, reading.trainId());
        assertEquals(25000, reading.voltage());
        assertEquals(12.5, reading.current());
        assertEquals(400, reading.accumulatorCharge());
        assertEquals(2, reading.accumulatorCount());
        assertTrue(ElectroEnergeticsTrainReader.readTrain(new Object()).isEmpty());
    }

    @Test
    void electroEnergeticsTractionGuardAcceptsWireAndBatteryPower() {
        ElectroEnergeticsTractionGuard guard = new ElectroEnergeticsTractionGuard();
        ExternalTrainFixture wireTrain = new ExternalTrainFixture(
                UUID.fromString("00000000-0000-0000-0000-000000000124"), 25000, 5, 0, 0
        );
        ExternalTrainFixture batteryTrain = new ExternalTrainFixture(
                UUID.fromString("00000000-0000-0000-0000-000000000125"), 0, 0, 250, 1
        );
        ExternalTrainFixture unpoweredTrain = new ExternalTrainFixture(
                UUID.fromString("00000000-0000-0000-0000-000000000126"), 0, 0, 0, 0
        );

        assertTrue(guard.inspect(wireTrain).ready());
        assertTrue(guard.inspect(batteryTrain).ready());
        assertEquals(ElectroEnergeticsTractionGuard.Status.NO_TRACTION_SOURCE,
                guard.inspect(unpoweredTrain).status());
        assertEquals(ElectroEnergeticsTractionGuard.Status.INCOMPATIBLE_TRAIN,
                guard.inspect(new Object()).status());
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
