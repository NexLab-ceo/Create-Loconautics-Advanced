package com.nexlab.loconauticsadvanced.railway.electric;

import com.nexlab.loconauticsadvanced.registry.LoconauticsAdvancedRegistries;
import com.nexlab.loconauticsadvanced.railway.integration.electricity.ElectricityIntegrationService;
import com.nexlab.loconauticsadvanced.railway.integration.electricity.ExternalElectricitySample;
import com.nexlab.loconauticsadvanced.railway.integration.electricity.NativeEnergyConverter;
import com.nexlab.loconauticsadvanced.railway.integration.electricity.PowerGridVoltageGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public final class RailwaySubstationBlockEntity extends BlockEntity {
    private static final int DEFAULT_VOLTAGE = 15_000;
    private static final long DEFAULT_SECTION_LIMIT = 100_000L;
    private static final long SOURCE_UPDATE_INTERVAL = 5L;

    private String sectionId;
    private int voltage = DEFAULT_VOLTAGE;
    private long sectionTransferLimit = DEFAULT_SECTION_LIMIT;
    private boolean enabled;
    private BlockPos newAgeSourcePos;
    private long conversionNumerator = 1;
    private long conversionDenominator = 1;
    private long conversionOutputLimit;
    private BlockPos powerGridReferencePos;
    private double powerGridTolerance = 0.05;
    private long bufferedNewAgeEnergy;
    private long lastPublishedOutput = -1;

    public RailwaySubstationBlockEntity(BlockPos pos, BlockState state) {
        this(LoconauticsAdvancedRegistries.RAILWAY_SUBSTATION_ENTITY.get(), pos, state);
    }

    public RailwaySubstationBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        registerWithNetwork();
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sectionId = tag.getString("SectionId");
        voltage = Math.max(1, tag.getInt("Voltage"));
        sectionTransferLimit = Math.max(0, tag.getLong("SectionTransferLimit"));
        enabled = tag.getBoolean("Enabled");
        if (tag.getBoolean("HasNewAgeSource")) {
            newAgeSourcePos = new BlockPos(
                    tag.getInt("SourceX"), tag.getInt("SourceY"), tag.getInt("SourceZ")
            );
            conversionNumerator = tag.getLong("ConversionNumerator");
            conversionDenominator = tag.getLong("ConversionDenominator");
            conversionOutputLimit = tag.getLong("ConversionOutputLimit");
            if (conversionNumerator <= 0 || conversionDenominator <= 0 || conversionOutputLimit < 0) {
                clearNewAgeSource();
            }
        }
        if (tag.getBoolean("HasPowerGridReference")) {
            powerGridReferencePos = new BlockPos(
                    tag.getInt("PowerGridX"), tag.getInt("PowerGridY"), tag.getInt("PowerGridZ")
            );
            powerGridTolerance = tag.getDouble("PowerGridTolerance");
            if (!Double.isFinite(powerGridTolerance) || powerGridTolerance < 0 || powerGridTolerance > 1) {
                powerGridReferencePos = null;
                powerGridTolerance = 0.05;
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("SectionId", getSectionId());
        tag.putInt("Voltage", voltage);
        tag.putLong("SectionTransferLimit", sectionTransferLimit);
        tag.putBoolean("Enabled", enabled);
        tag.putBoolean("HasNewAgeSource", newAgeSourcePos != null);
        if (newAgeSourcePos != null) {
            tag.putInt("SourceX", newAgeSourcePos.getX());
            tag.putInt("SourceY", newAgeSourcePos.getY());
            tag.putInt("SourceZ", newAgeSourcePos.getZ());
            tag.putLong("ConversionNumerator", conversionNumerator);
            tag.putLong("ConversionDenominator", conversionDenominator);
            tag.putLong("ConversionOutputLimit", conversionOutputLimit);
        }
        tag.putBoolean("HasPowerGridReference", powerGridReferencePos != null);
        if (powerGridReferencePos != null) {
            tag.putInt("PowerGridX", powerGridReferencePos.getX());
            tag.putInt("PowerGridY", powerGridReferencePos.getY());
            tag.putInt("PowerGridZ", powerGridReferencePos.getZ());
            tag.putDouble("PowerGridTolerance", powerGridTolerance);
        }
    }

    public String getSectionId() {
        if (sectionId == null || sectionId.isBlank()) {
            String dimension = level == null ? "unknown" : level.dimension().location().toString();
            sectionId = dimension + "@" + worldPosition.getX() + ","
                    + worldPosition.getY() + "," + worldPosition.getZ();
        }
        return sectionId;
    }

    public void configure(String sectionId, int voltage, long sectionTransferLimit, boolean enabled) {
        if (sectionId == null || sectionId.isBlank() || voltage <= 0 || sectionTransferLimit < 0) {
            throw new IllegalArgumentException("Invalid substation configuration");
        }
        String previousSectionId = getSectionId();
        String nextSectionId = sectionId.trim();
        if (!previousSectionId.equals(nextSectionId) && level instanceof ServerLevel serverLevel) {
            RailwayElectricalSavedData data = RailwayElectricalSavedData.get(serverLevel.getServer());
            data.removeSubstation("substation:" + previousSectionId);
            data.removeSection(previousSectionId);
        }
        this.sectionId = nextSectionId;
        this.voltage = voltage;
        this.sectionTransferLimit = sectionTransferLimit;
        this.enabled = enabled;
        setChanged();
        registerWithNetwork();
    }

    /**
     * Connects a New Age generator-coil block entity in this dimension.
     * The rational ratio is explicit; no guessed FE/watt conversion is used.
     */
    public void connectNewAgeGenerator(
            BlockPos sourcePos, long numerator, long denominator, long outputLimit) {
        if (sourcePos == null || numerator <= 0 || denominator <= 0 || outputLimit < 0) {
            throw new IllegalArgumentException("Invalid New Age source connection");
        }
        newAgeSourcePos = sourcePos.immutable();
        conversionNumerator = numerator;
        conversionDenominator = denominator;
        conversionOutputLimit = outputLimit;
        sectionTransferLimit = Math.max(sectionTransferLimit, outputLimit);
        enabled = true;
        bufferedNewAgeEnergy = 0;
        lastPublishedOutput = -1;
        setChanged();
        registerWithNetwork();
    }

    public void disconnectNewAgeGenerator() {
        clearNewAgeSource();
        bufferedNewAgeEnergy = 0;
        lastPublishedOutput = -1;
        enabled = false;
        setChanged();
        registerWithNetwork();
    }

    private void clearNewAgeSource() {
        newAgeSourcePos = null;
        conversionNumerator = 1;
        conversionDenominator = 1;
        conversionOutputLimit = 0;
    }

    public void connectPowerGridVoltageReference(BlockPos referencePos, double toleranceFraction) {
        if (referencePos == null || !Double.isFinite(toleranceFraction)
                || toleranceFraction < 0 || toleranceFraction > 1) {
            throw new IllegalArgumentException("Invalid Power Grid voltage reference");
        }
        powerGridReferencePos = referencePos.immutable();
        powerGridTolerance = toleranceFraction;
        lastPublishedOutput = -1;
        setChanged();
    }

    public void disconnectPowerGridVoltageReference() {
        powerGridReferencePos = null;
        powerGridTolerance = 0.05;
        lastPublishedOutput = -1;
        setChanged();
    }

    public int getVoltage() {
        return voltage;
    }

    public long getSectionTransferLimit() {
        return sectionTransferLimit;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public BlockPos getNewAgeSourcePos() {
        return newAgeSourcePos;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  RailwaySubstationBlockEntity substation) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        boolean powerGridVoltageCompatible = substation.isPowerGridVoltageCompatible(level);
        if (substation.enabled && substation.newAgeSourcePos != null && powerGridVoltageCompatible) {
            BlockEntity source = level.getBlockEntity(substation.newAgeSourcePos);
            ElectricityIntegrationService.drainNewAgeGenerator(source).ifPresent(generated -> {
                substation.bufferedNewAgeEnergy = saturatedAdd(
                        substation.bufferedNewAgeEnergy, generated.nativeUnits()
                );
            });
        }

        if (level.getGameTime() % SOURCE_UPDATE_INTERVAL == 0) {
            substation.publishSourceOutput(serverLevel, powerGridVoltageCompatible);
        }
    }

    private void publishSourceOutput(ServerLevel serverLevel, boolean powerGridVoltageCompatible) {
        long output = 0;
        if (enabled && newAgeSourcePos != null && conversionOutputLimit > 0 && powerGridVoltageCompatible) {
            NativeEnergyConverter converter = new NativeEnergyConverter(
                    ExternalElectricitySample.Unit.NEW_AGE_ENERGY_UNIT,
                    ExternalElectricitySample.Unit.RAILWAY_POWER_UNIT,
                    conversionNumerator,
                    conversionDenominator,
                    conversionOutputLimit
            );
            output = converter.convert(
                    bufferedNewAgeEnergy, ExternalElectricitySample.Unit.NEW_AGE_ENERGY_UNIT
            ).orElse(0);
        }
        bufferedNewAgeEnergy = 0;

        if (output == lastPublishedOutput) {
            return;
        }
        RailwayElectricalSavedData data = RailwayElectricalSavedData.get(serverLevel.getServer());
        data.putSubstation(new ElectricPowerNetwork.Substation(
                "substation:" + getSectionId(), getSectionId(), voltage, output, enabled && output > 0
        ));
        lastPublishedOutput = output;
    }

    private boolean isPowerGridVoltageCompatible(Level level) {
        if (powerGridReferencePos == null) {
            return true;
        }
        BlockEntity reference = level.getBlockEntity(powerGridReferencePos);
        return new PowerGridVoltageGuard().inspect(reference, voltage, powerGridTolerance).compatible();
    }

    public void registerWithNetwork() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        RailwayElectricalSavedData data = RailwayElectricalSavedData.get(serverLevel.getServer());
        String id = getSectionId();
        data.putSection(new ElectricPowerNetwork.Section(id, voltage, sectionTransferLimit, enabled));
        // A substation has no output until a real source adapter publishes it.
        data.putSubstation(new ElectricPowerNetwork.Substation(
                "substation:" + id, id, voltage, 0, false
        ));
        lastPublishedOutput = 0;
    }

    public void removeFromNetwork() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        RailwayElectricalSavedData data = RailwayElectricalSavedData.get(serverLevel.getServer());
        String id = getSectionId();
        data.removeSubstation("substation:" + id);
        data.removeSection(id);
    }

    private static long saturatedAdd(long first, long second) {
        if (second > Long.MAX_VALUE - first) {
            return Long.MAX_VALUE;
        }
        return first + second;
    }
}
