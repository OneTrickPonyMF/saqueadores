package com.saqueadores.loot;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.saqueadores.registry.ModLoot;
import com.saqueadores.tacz.WeaponLoadout;
import com.tacz.guns.api.item.IGun;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/** Cambia el ítem por un arma de fuego de TACZ al azar (de las listas de la configuración), sin balas. */
public class RandomGunFunction extends LootItemConditionalFunction {
    protected RandomGunFunction(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext ctx) {
        ItemStack gun = WeaponLoadout.create(ctx.getRandom(), WeaponLoadout.randomGunClass(ctx.getRandom()));
        IGun g = IGun.getIGunOrNull(gun);
        if (g == null) {
            return ItemStack.EMPTY;
        }
        g.setCurrentAmmoCount(gun, 0);
        g.setBulletInBarrel(gun, false);
        return gun;
    }

    @Override
    public LootItemFunctionType getType() {
        return ModLoot.RANDOM_GUN.get();
    }

    public static class Serializer extends LootItemConditionalFunction.Serializer<RandomGunFunction> {
        @Override
        public RandomGunFunction deserialize(JsonObject json, JsonDeserializationContext ctx, LootItemCondition[] conditions) {
            return new RandomGunFunction(conditions);
        }
    }
}
