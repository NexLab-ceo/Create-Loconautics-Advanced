package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import java.util.Optional;

/** Read-only adapter for a Create: Electro Energetics-compatible train object. */
public final class ElectroEnergeticsProvider implements ExternalElectricityProvider {
    @Override
    public String providerId() {
        return "electroenergetics";
    }

    @Override
    public Optional<ExternalElectricitySample> sample(Object source, long serverTick) {
        if (serverTick < 0) {
            return Optional.empty();
        }
        return ElectroEnergeticsTrainReader.readTrain(source).flatMap(train -> {
            double apparentPower = train.voltage() * train.current();
            if (!Double.isFinite(apparentPower)) {
                return Optional.empty();
            }
            return Optional.of(new ExternalElectricitySample(
                    providerId(),
                    train.trainId().toString(),
                    train.voltage(),
                    train.current(),
                    apparentPower,
                    ExternalElectricitySample.Unit.VOLT_AMPERE,
                    serverTick
            ));
        });
    }
}
