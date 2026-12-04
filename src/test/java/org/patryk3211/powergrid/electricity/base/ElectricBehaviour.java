package org.patryk3211.powergrid.electricity.base;

import java.util.List;

/** Test fixture mirroring the Power Grid behaviour/terminal telemetry shape. */
public final class ElectricBehaviour {
    public static final Type TYPE = new Type();
    private final List<Terminal> externalNodes;

    public ElectricBehaviour(List<Terminal> externalNodes) {
        this.externalNodes = List.copyOf(externalNodes);
    }

    public List<Terminal> getExternalNodes() {
        return externalNodes;
    }

    public static final class Type {
    }

    public static final class Terminal {
        private final double voltage;

        public Terminal(double voltage) {
            this.voltage = voltage;
        }

        public double getVoltage() {
            return voltage;
        }

    }
}
