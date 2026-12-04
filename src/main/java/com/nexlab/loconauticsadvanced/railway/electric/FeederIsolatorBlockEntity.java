package com.nexlab.loconauticsadvanced.railway.electric;

import com.nexlab.loconauticsadvanced.registry.LoconauticsAdvancedRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;

public final class FeederIsolatorBlockEntity extends BlockEntity {
    private String firstSection = "";
    private String secondSection = "";
    private boolean closed;

    public FeederIsolatorBlockEntity(BlockPos pos, BlockState state) {
        this(LoconauticsAdvancedRegistries.FEEDER_ISOLATOR_ENTITY.get(), pos, state);
    }

    public FeederIsolatorBlockEntity(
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
        firstSection = tag.getString("FirstSection");
        secondSection = tag.getString("SecondSection");
        closed = tag.getBoolean("Closed");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("FirstSection", firstSection);
        tag.putString("SecondSection", secondSection);
        tag.putBoolean("Closed", closed);
    }

    public void configure(String firstSection, String secondSection, boolean closed) {
        if (firstSection == null || firstSection.isBlank()
                || secondSection == null || secondSection.isBlank()
                || firstSection.equals(secondSection)) {
            throw new IllegalArgumentException("An isolator needs two distinct section IDs");
        }
        removeFromNetwork();
        this.firstSection = firstSection.trim();
        this.secondSection = secondSection.trim();
        this.closed = closed;
        syncBlockState();
        setChanged();
        registerWithNetwork();
    }

    public void setClosed(boolean closed) {
        if (this.closed == closed) {
            return;
        }
        this.closed = closed;
        syncBlockState();
        setChanged();
        registerWithNetwork();
    }

    private void syncBlockState() {
        if (level != null && !level.isClientSide && getBlockState().hasProperty(FeederIsolatorBlock.OPEN)) {
            level.setBlock(worldPosition, getBlockState().setValue(FeederIsolatorBlock.OPEN, !closed), 3);
        }
    }

    public boolean isClosed() {
        return closed;
    }

    public void registerWithNetwork() {
        if (!(level instanceof ServerLevel serverLevel)
                || firstSection.isBlank() || secondSection.isBlank()) {
            return;
        }
        try {
            RailwayElectricalSavedData.get(serverLevel.getServer()).putLink(
                    new ElectricPowerNetwork.Link(firstSection, secondSection, closed)
            );
        } catch (IllegalArgumentException ignored) {
            // Missing sections leave the feeder open; no phantom connection is created.
        }
    }

    public void removeFromNetwork() {
        if (!(level instanceof ServerLevel serverLevel)
                || firstSection.isBlank() || secondSection.isBlank()) {
            return;
        }
        RailwayElectricalSavedData.get(serverLevel.getServer()).removeLink(firstSection, secondSection);
    }
}
