package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Read-only adapter for every external terminal on a Power Grid block entity. */
public final class PowerGridProvider implements ExternalElectricityProvider {
    @Override
    public String providerId() {
        return "powergrid";
    }

    @Override
    public Optional<ExternalElectricitySample> sample(Object source, long serverTick) {
        return samples(source, serverTick).filter(readings -> !readings.isEmpty())
                .map(readings -> readings.get(0));
    }

    public Optional<List<ExternalElectricitySample>> samples(Object source, long serverTick) {
        if (source == null || serverTick < 0) {
            return Optional.empty();
        }

        return PowerGridTelemetryReader.read(source).flatMap(terminals -> {
            if (terminals.isEmpty()) {
                return Optional.empty();
            }
            List<ExternalElectricitySample> readings = new ArrayList<>(terminals.size());
            for (PowerGridTelemetryReader.TerminalReading terminal : terminals) {
                double power = terminal.voltage() * terminal.current();
                if (!Double.isFinite(power)) {
                    return Optional.empty();
                }
                readings.add(new ExternalElectricitySample(
                        providerId(),
                        source.getClass().getName() + "#terminal-" + terminal.terminal(),
                        terminal.voltage(),
                        terminal.current(),
                        power,
                        ExternalElectricitySample.Unit.VOLT_AMPERE,
                        serverTick
                ));
            }
            return Optional.of(List.copyOf(readings));
        });
    }
}
