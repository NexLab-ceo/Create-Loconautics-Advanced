package com.nexlab.loconauticsadvanced.railway.electric;

import com.mojang.serialization.MapCodec;
import com.nexlab.loconauticsadvanced.registry.LoconauticsAdvancedRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class FeederIsolatorBlock extends BaseEntityBlock {
    public static final MapCodec<FeederIsolatorBlock> CODEC = simpleCodec(FeederIsolatorBlock::new);

    public FeederIsolatorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FeederIsolatorBlockEntity(
                LoconauticsAdvancedRegistries.FEEDER_ISOLATOR_ENTITY.get(), pos, state
        );
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof FeederIsolatorBlockEntity isolator) {
            isolator.removeFromNetwork();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
