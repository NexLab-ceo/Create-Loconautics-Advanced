package com.nexlab.loconauticsadvanced.railway.electric;

import com.nexlab.loconauticsadvanced.registry.LoconauticsAdvancedRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerLevel;

public final class RailwaySubstationBlockEntity extends BlockEntity {
    private static final int DEFAULT_VOLTAGE = 15_000;
    private static final long DEFAULT_MAX_POWER = 0L;

    private String sectionId;
    private int voltage = DEFAULT_VOLTAGE;
    private long maxPower = DEFAULT_MAX_POWER;
    private boolean enabled = false;

    public RailwaySubstationBlockEntity(BlockPos pos, BlockState state) {
        this(LoconauticsAdvancedRegistries.RAILWAY_SUBSTATION_ENTITY.get(), pos, state);
    }

    public RailwaySubstationBlockEntity(
            net.minecraft.world.level.block.entity.BlockEntityType<?> type,
            BlockPos pos,
            BlockState state) {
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
        maxPower = Math.max(0, tag.getLong("MaxPower"));
        enabled = tag.getBoolean("Enabled");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("SectionId", getSectionId());
        tag.putInt("Voltage", voltage);
        tag.putLong("MaxPower", maxPower);
        tag.putBoolean("Enabled", enabled);
    }

    public String getSectionId() {
        if (sectionId == null || sectionId.isBlank()) {
            String dimension = level == null
                    ? "unknown"
                    : level.dimension().location().toString();
            sectionId = dimension + "@" + worldPosition.getX() + ","
                    + worldPosition.getY() + "," + worldPosition.getZ();
        }
        return sectionId;
    }

    public void configure(int voltage, long maxPower, boolean enabled) {
        configure(getSectionId(), voltage, maxPower, enabled);
    }

    public void configure(String sectionId, int voltage, long maxPower, boolean enabled) {
        if (sectionId == null || sectionId.isBlank() || voltage <= 0 || maxPower < 0) {
            throw new IllegalArgumentException("Invalid substation configuration");
        }
        this.sectionId = sectionId.trim();
        this.voltage = voltage;
        this.maxPower = maxPower;
        this.enabled = enabled;
        setChanged();
        registerWithNetwork();
    }

    public int getVoltage() {
        return voltage;
    }

    public long getMaxPower() {
        return maxPower;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void registerWithNetwork() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        RailwayElectricalSavedData data = RailwayElectricalSavedData.get(serverLevel.getServer());
        String id = getSectionId();
        data.putSection(new ElectricPowerNetwork.Section(id, voltage, maxPower, enabled));
        data.putSubstation(new ElectricPowerNetwork.Substation(
                "substation:" + id, id, voltage, maxPower, enabled
        ));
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
}
