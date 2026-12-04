package com.nexlab.loconauticsadvanced.railway.electric;

import com.mojang.serialization.MapCodec;
import com.nexlab.loconauticsadvanced.registry.LoconauticsAdvancedRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class FeederIsolatorBlock extends BaseEntityBlock {
    public static final MapCodec<FeederIsolatorBlock> CODEC = simpleCodec(FeederIsolatorBlock::new);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    public FeederIsolatorBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(OPEN, true));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(OPEN);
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
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof FeederIsolatorBlockEntity isolator) {
            isolator.setClosed(state.getValue(OPEN));
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof FeederIsolatorBlockEntity isolator) {
            isolator.removeFromNetwork();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
