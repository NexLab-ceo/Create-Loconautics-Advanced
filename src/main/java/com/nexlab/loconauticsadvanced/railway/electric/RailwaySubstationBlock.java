package com.nexlab.loconauticsadvanced.railway.electric;

import com.mojang.serialization.MapCodec;
import com.nexlab.loconauticsadvanced.registry.LoconauticsAdvancedRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public final class RailwaySubstationBlock extends BaseEntityBlock {
    public static final MapCodec<RailwaySubstationBlock> CODEC =
            simpleCodec(RailwaySubstationBlock::new);

    public RailwaySubstationBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RailwaySubstationBlockEntity(
                LoconauticsAdvancedRegistries.RAILWAY_SUBSTATION_ENTITY.get(), pos, state
        );
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return createTickerHelper(
                type,
                LoconauticsAdvancedRegistries.RAILWAY_SUBSTATION_ENTITY.get(),
                RailwaySubstationBlockEntity::serverTick
        );
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof RailwaySubstationBlockEntity substation) {
            substation.removeFromNetwork();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
