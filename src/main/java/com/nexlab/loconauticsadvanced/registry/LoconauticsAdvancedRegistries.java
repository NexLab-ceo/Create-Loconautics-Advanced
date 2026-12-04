package com.nexlab.loconauticsadvanced.registry;

import com.nexlab.loconauticsadvanced.LoconauticsAdvanced;
import com.nexlab.loconauticsadvanced.railway.electric.RailwaySubstationBlock;
import com.nexlab.loconauticsadvanced.railway.electric.FeederIsolatorBlock;
import com.nexlab.loconauticsadvanced.railway.electric.RailwaySubstationBlockEntity;
import com.nexlab.loconauticsadvanced.railway.electric.FeederIsolatorBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class LoconauticsAdvancedRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(Registries.BLOCK, LoconauticsAdvanced.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(Registries.ITEM, LoconauticsAdvanced.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, LoconauticsAdvanced.MOD_ID);

    public static final Supplier<Block> RAILWAY_SUBSTATION = BLOCKS.register(
            "railway_substation",
            () -> new RailwaySubstationBlock(BlockBehaviour.Properties.of().strength(3.5F).requiresCorrectToolForDrops())
    );

    public static final Supplier<Block> FEEDER_ISOLATOR = BLOCKS.register(
            "feeder_isolator",
            () -> new FeederIsolatorBlock(BlockBehaviour.Properties.of().strength(3.0F).requiresCorrectToolForDrops())
    );

    public static final Supplier<Item> FEEDER_ISOLATOR_ITEM = ITEMS.register(
            "feeder_isolator",
            () -> new BlockItem(FEEDER_ISOLATOR.get(), new Item.Properties())
    );

    public static final Supplier<Item> RAILWAY_SUBSTATION_ITEM = ITEMS.register(
            "railway_substation",
            () -> new BlockItem(RAILWAY_SUBSTATION.get(), new Item.Properties())
    );

    public static final Supplier<BlockEntityType<RailwaySubstationBlockEntity>> RAILWAY_SUBSTATION_ENTITY =
            BLOCK_ENTITY_TYPES.register("railway_substation",
                    () -> BlockEntityType.Builder.of(RailwaySubstationBlockEntity::new,
                            RAILWAY_SUBSTATION.get()).build(null));

    public static final Supplier<BlockEntityType<FeederIsolatorBlockEntity>> FEEDER_ISOLATOR_ENTITY =
            BLOCK_ENTITY_TYPES.register("feeder_isolator",
                    () -> BlockEntityType.Builder.of(FeederIsolatorBlockEntity::new,
                            FEEDER_ISOLATOR.get()).build(null));

    private LoconauticsAdvancedRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITY_TYPES.register(modEventBus);
    }
}
