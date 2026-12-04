package com.nexlab.loconauticsadvanced.railway.electric;

import com.nexlab.loconauticsadvanced.registry.LoconauticsAdvancedRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class RailwaySubstationBlock extends BaseEntityBlock {
    public RailwaySubstationBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RailwaySubstationBlockEntity(
                LoconauticsAdvancedRegistries.RAILWAY_SUBSTATION_ENTITY.get(), pos, state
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
