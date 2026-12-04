package org.antarcticgardens.cna.content.electricity.generation.coil;

/** Test fixture that mirrors New Age's generator-coil native drain contract. */
public final class GeneratorCoilBlockEntity {
    private long generatedEnergy;

    public GeneratorCoilBlockEntity(long generatedEnergy) {
        this.generatedEnergy = generatedEnergy;
    }

    public long takeGeneratedEnergy() {
        long result = generatedEnergy;
        generatedEnergy = 0;
        return result;
    }
}
