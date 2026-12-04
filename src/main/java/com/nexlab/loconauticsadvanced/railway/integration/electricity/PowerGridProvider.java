package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import java.util.Optional;

/** Read-only adapter for a Power Grid electric block entity. */
public final class PowerGridProvider implements ExternalElectricityProvider {
    @Override
    public String providerId() {
        return "powergrid";
    }

    @Override
    public Optional<ExternalElectricitySample> sample(Object source, long serverTick) {
        if (serverTick < 0) {
            return Optional.empty();
        }
        return PowerGridTelemetryReader.read(source).flatMap(terminals -> {
            if (terminals.isEmpty()) {
                return Optional.empty();
            }
            PowerGridTelemetryReader.TerminalReading terminal = terminals.get(0);
            double power = terminal.voltage() * terminal.current();
            if (!Double.isFinite(power)) {
                return Optional.empty();
            }
            return Optional.of(new ExternalElectricitySample(
                    providerId(),
                    source.getClass().getName() + "#terminal-" + terminal.terminal(),
                    terminal.voltage(),
                    terminal.current(),
                    power,
                    ExternalElectricitySample.Unit.VOLT_AMPERE,
                    serverTick
            ));
        });
    }
}
