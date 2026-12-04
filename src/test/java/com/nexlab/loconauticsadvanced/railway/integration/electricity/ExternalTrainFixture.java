package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import com.george_vi.electroenergetics.mixin_interfaces.ICEETrainExtension;

import java.util.UUID;

public final class ExternalTrainFixture implements ICEETrainExtension {
    private final UUID id;
    private final Data data;

    public ExternalTrainFixture(UUID id, double voltage, double current, double charge, int accumulators) {
        this.id = id;
        this.data = new Data(voltage, current, charge, accumulators, false);
    }

    public UUID id() {
        return id;
    }

    @Override
    public Object getElectricTrainData() {
        return data;
    }

    static final class Data {
        private final double lastVoltage;
        private final double displayCurrent;
        private final double accumulatorCharge;
        private final int accumulators;
        private final boolean hasCreativeSource;

        Data(double voltage, double current, double charge, int accumulators, boolean creativeSource) {
            this.lastVoltage = voltage;
            this.displayCurrent = current;
            this.accumulatorCharge = charge;
            this.accumulators = accumulators;
            this.hasCreativeSource = creativeSource;
        }
    }
}
