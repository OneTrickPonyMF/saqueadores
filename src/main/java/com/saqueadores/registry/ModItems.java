package com.saqueadores.registry;

import com.saqueadores.SaqueadoresMod;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, SaqueadoresMod.MOD_ID);

    public static final RegistryObject<Item> SAQUEADOR_SPAWN_EGG = ITEMS.register("saqueador_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.SAQUEADOR, 0x4A4A3A, 0x8B1A1A, new Item.Properties()));

    private ModItems() {}

    public static void onCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(SAQUEADOR_SPAWN_EGG);
        }
    }
}
