package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;

public final class PowerGridBlockEntityFixture {
    private final ElectricBehaviour behaviour;

    public PowerGridBlockEntityFixture(ElectricBehaviour behaviour) {
        this.behaviour = behaviour;
    }

    public ElectricBehaviour getBehaviour(ElectricBehaviour.Type type) {
        return behaviour;
    }
}
