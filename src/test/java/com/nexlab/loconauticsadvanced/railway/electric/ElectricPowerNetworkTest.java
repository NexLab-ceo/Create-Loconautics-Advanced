package com.nexlab.loconauticsadvanced.railway.electric;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ElectricPowerNetworkTest {
    private final ElectricPowerNetwork network = new ElectricPowerNetwork();
    private final UUID trainA = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private final UUID trainB = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private List<ElectricPowerNetwork.Section> sections() {
        return List.of(
                new ElectricPowerNetwork.Section("A", 25000, 800, true),
                new ElectricPowerNetwork.Section("B", 25000, 800, true),
                new ElectricPowerNetwork.Section("C", 25000, 800, true));
    }

    @Test void distributesSubstationPowerAcrossConnectedSections() {
        var result = network.evaluate(sections(),
                List.of(new ElectricPowerNetwork.Link("A", "B", true),
                        new ElectricPowerNetwork.Link("B", "C", true)),
                List.of(new ElectricPowerNetwork.Substation("grid", "A", 25000, 1500, true)),
                List.of(new ElectricPowerNetwork.TrainLoad(trainA, "B", 700, 1),
                        new ElectricPowerNetwork.TrainLoad(trainB, "C", 700, 1)));

        assertEquals(1500, result.availablePower());
        assertEquals(1400, result.allocatedPower());
        assertEquals(ElectricPowerNetwork.LoadState.POWERED, result.trainLoads().get(trainA).state());
        assertEquals(ElectricPowerNetwork.LoadState.POWERED, result.trainLoads().get(trainB).state());
    }

    @Test void higherPriorityTrainReceivesLimitedSupplyFirst() {
        var result = network.evaluate(sections(), List.of(new ElectricPowerNetwork.Link("A", "B", true)),
                List.of(new ElectricPowerNetwork.Substation("grid", "A", 25000, 900, true)),
                List.of(new ElectricPowerNetwork.TrainLoad(trainB, "B", 700, 1),
                        new ElectricPowerNetwork.TrainLoad(trainA, "A", 700, 10)));

        assertEquals(700, result.trainLoads().get(trainA).allocatedPower());
        assertEquals(200, result.trainLoads().get(trainB).allocatedPower());
        assertEquals(ElectricPowerNetwork.LoadState.INSUFFICIENT_POWER, result.trainLoads().get(trainB).state());
    }

    @Test void isolatedFeederCannotPowerDownstreamSection() {
        var result = network.evaluate(sections(), List.of(new ElectricPowerNetwork.Link("A", "B", false)),
                List.of(new ElectricPowerNetwork.Substation("grid", "A", 25000, 2000, true)),
                List.of(new ElectricPowerNetwork.TrainLoad(trainA, "B", 300, 0)));

        assertEquals(ElectricPowerNetwork.LoadState.NO_SUPPLY, result.trainLoads().get(trainA).state());
    }

    @Test void voltageMismatchFailsClosed() {
        var result = network.evaluate(sections(), List.of(),
                List.of(new ElectricPowerNetwork.Substation("wrong-voltage", "A", 1500, 2000, true)),
                List.of(new ElectricPowerNetwork.TrainLoad(trainA, "A", 300, 0)));

        assertEquals(ElectricPowerNetwork.LoadState.VOLTAGE_MISMATCH, result.trainLoads().get(trainA).state());
    }

    @Test void disabledSectionIsIsolated() {
        var section = new ElectricPowerNetwork.Section("A", 25000, 800, false);
        var result = network.evaluate(List.of(section), List.of(),
                List.of(new ElectricPowerNetwork.Substation("grid", "A", 25000, 1000, true)),
                List.of(new ElectricPowerNetwork.TrainLoad(trainA, "A", 300, 0)));

        assertEquals(ElectricPowerNetwork.LoadState.ISOLATED, result.trainLoads().get(trainA).state());
        assertEquals(ElectricPowerNetwork.SectionState.ISOLATED, result.sections().get("A").state());
    }

    @Test void sectionCapacityLimitsTrainEvenWhenSubstationHasPower() {
        var result = network.evaluate(List.of(new ElectricPowerNetwork.Section("A", 25000, 250, true)),
                List.of(), List.of(new ElectricPowerNetwork.Substation("grid", "A", 25000, 2000, true)),
                List.of(new ElectricPowerNetwork.TrainLoad(trainA, "A", 500, 0)));

        assertEquals(250, result.trainLoads().get(trainA).allocatedPower());
        assertEquals(ElectricPowerNetwork.LoadState.SECTION_LIMIT, result.trainLoads().get(trainA).state());
    }

    @Test void substationCapacityAdditionSaturatesInsteadOfOverflowing() {
        var result = network.evaluate(
                List.of(new ElectricPowerNetwork.Section("A", 25000, Long.MAX_VALUE, true)),
                List.of(),
                List.of(
                        new ElectricPowerNetwork.Substation("grid-a", "A", 25000, Long.MAX_VALUE, true),
                        new ElectricPowerNetwork.Substation("grid-b", "A", 25000, Long.MAX_VALUE, true)
                ),
                List.of(new ElectricPowerNetwork.TrainLoad(trainA, "A", Long.MAX_VALUE, 0))
        );

        assertEquals(Long.MAX_VALUE, result.availablePower());
        assertEquals(Long.MAX_VALUE, result.allocatedPower());
        assertEquals(ElectricPowerNetwork.LoadState.POWERED, result.trainLoads().get(trainA).state());
    }

    @Test void zeroOutputSubstationDoesNotMarkSectionPowered() {
        var result = network.evaluate(
                List.of(new ElectricPowerNetwork.Section("A", 25000, 800, true)),
                List.of(),
                List.of(new ElectricPowerNetwork.Substation("grid", "A", 25000, 0, true)),
                List.of(new ElectricPowerNetwork.TrainLoad(trainA, "A", 300, 0))
        );

        assertEquals(ElectricPowerNetwork.SectionState.NO_SUPPLY, result.sections().get("A").state());
        assertEquals(ElectricPowerNetwork.LoadState.NO_SUPPLY, result.trainLoads().get(trainA).state());
    }

    @Test void unknownSectionsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> network.evaluate(sections(), List.of(),
                List.of(new ElectricPowerNetwork.Substation("grid", "missing", 25000, 1000, true)), List.of()));
    }
}
