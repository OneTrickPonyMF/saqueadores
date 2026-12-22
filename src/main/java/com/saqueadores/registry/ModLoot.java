package com.saqueadores.registry;

import com.saqueadores.SaqueadoresMod;
import com.saqueadores.loot.OptionalItemFunction;
import com.saqueadores.loot.RandomAmmoFunction;
import com.saqueadores.loot.RandomGunFunction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Funciones de botín propias, para usar en las tablas (.json). */
public final class ModLoot {
    public static final DeferredRegister<LootItemFunctionType> LOOT_FUNCTIONS =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, SaqueadoresMod.MOD_ID);

    /** {"function":"saqueadores:arma_al_azar"}: un arma de TACZ de la configuración, descargada. */
    public static final RegistryObject<LootItemFunctionType> RANDOM_GUN = LOOT_FUNCTIONS.register("arma_al_azar",
            () -> new LootItemFunctionType(new RandomGunFunction.Serializer()));
    /** {"function":"saqueadores:municion_al_azar"}: munición de un arma de la configuración (cantidad = la del ítem). */
    public static final RegistryObject<LootItemFunctionType> RANDOM_AMMO = LOOT_FUNCTIONS.register("municion_al_azar",
            () -> new LootItemFunctionType(new RandomAmmoFunction.Serializer()));
    /** {"function":"saqueadores:item_opcional","item":"firstaid:bandage","sino":"minecraft:bread"}. */
    public static final RegistryObject<LootItemFunctionType> OPTIONAL_ITEM = LOOT_FUNCTIONS.register("item_opcional",
            () -> new LootItemFunctionType(new OptionalItemFunction.Serializer()));

    private ModLoot() {}
}
