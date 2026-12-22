package com.saqueadores.loot;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.saqueadores.registry.ModLoot;
import com.saqueadores.tacz.WeaponClass;
import com.saqueadores.tacz.WeaponLoadout;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.resource.index.CommonGunIndex;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/** Cambia el ítem por munición de un arma al azar de la configuración; conserva la cantidad. */
public class RandomAmmoFunction extends LootItemConditionalFunction {
    protected RandomAmmoFunction(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext ctx) {
        RandomSource r = ctx.getRandom();
        for (int t = 0; t < 6; t++) {
            for (String s : WeaponLoadout.idsFor(WeaponClass.GUNS[r.nextInt(WeaponClass.GUNS.length)])) {
                ResourceLocation id = ResourceLocation.tryParse(s);
                Optional<CommonGunIndex> index = id == null ? Optional.empty() : TimelessAPI.getCommonGunIndex(id);
                if (index.isPresent()) {
                    ItemStack ammo = AmmoItemBuilder.create().setId(index.get().getGunData().getAmmoId()).setCount(1).build();
                    ammo.setCount(Math.max(1, Math.min(stack.getCount(), ammo.getMaxStackSize())));
                    return ammo;
                }
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public LootItemFunctionType getType() {
        return ModLoot.RANDOM_AMMO.get();
    }

    public static class Serializer extends LootItemConditionalFunction.Serializer<RandomAmmoFunction> {
        @Override
        public RandomAmmoFunction deserialize(JsonObject json, JsonDeserializationContext ctx, LootItemCondition[] conditions) {
            return new RandomAmmoFunction(conditions);
        }
    }
}
