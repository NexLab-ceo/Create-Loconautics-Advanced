package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import java.util.Objects;
import java.util.Optional;

/**
 * Checks the traction sources already managed by Create: Electro Energetics.
 * This does not replace CEE's pantograph, wire or battery simulation.
 */
public final class ElectroEnergeticsTractionGuard {
    public enum Status {
        READY,
        INCOMPATIBLE_TRAIN,
        NO_TRACTION_SOURCE
    }

    public record Decision(Status status,
                           ElectroEnergeticsTrainReader.TrainElectricalReading reading) {
        public Decision {
            Objects.requireNonNull(status, "status");
        }

        public boolean ready() {
            return status == Status.READY;
        }
    }

    public Decision inspect(Object createTrain) {
        Optional<ElectroEnergeticsTrainReader.TrainElectricalReading> optional =
                ElectroEnergeticsTrainReader.readTrain(createTrain);
        if (optional.isEmpty()) {
            return new Decision(Status.INCOMPATIBLE_TRAIN, null);
        }

        ElectroEnergeticsTrainReader.TrainElectricalReading reading = optional.get();
        boolean overheadSupply = reading.voltage() > 0;
        boolean batterySupply = reading.accumulatorCount() > 0 && reading.accumulatorCharge() > 0;
        if (!overheadSupply && !batterySupply && !reading.creativeSource()) {
            return new Decision(Status.NO_TRACTION_SOURCE, reading);
        }
        return new Decision(Status.READY, reading);
    }
}
