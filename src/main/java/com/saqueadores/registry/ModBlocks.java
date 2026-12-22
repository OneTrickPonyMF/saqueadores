package com.saqueadores.registry;

import com.saqueadores.SaqueadoresMod;
import com.saqueadores.block.CampCoreBlock;
import com.saqueadores.block.CampCoreBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, SaqueadoresMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, SaqueadoresMod.MOD_ID);

    /** Núcleo del campamento: parece adoquín, va bajo la fogata, no se puede romper ni deja nada. */
    public static final RegistryObject<Block> CAMP_CORE = BLOCKS.register("nucleo_campamento",
            () -> new CampCoreBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .strength(-1.0F, 3600000.0F).noLootTable().sound(SoundType.STONE)));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<CampCoreBlockEntity>> CAMP_CORE_BE = BLOCK_ENTITIES.register(
            "nucleo_campamento", () -> BlockEntityType.Builder.of(CampCoreBlockEntity::new, CAMP_CORE.get()).build(null));

    private ModBlocks() {}
}
