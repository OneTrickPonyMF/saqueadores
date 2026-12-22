package com.saqueadores.loot;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import com.saqueadores.registry.ModLoot;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Cambia el ítem por uno de otro mod si está instalado ("item"), o por otro si no ("sino"); conserva la cantidad.
 * Así la tabla carga igual aunque falte ese mod.
 */
public class OptionalItemFunction extends LootItemConditionalFunction {
    private final ResourceLocation item;
    private final ResourceLocation fallback;

    protected OptionalItemFunction(LootItemCondition[] conditions, ResourceLocation item, ResourceLocation fallback) {
        super(conditions);
        this.item = item;
        this.fallback = fallback;
    }

    private static Item find(ResourceLocation id) {
        if (id == null || !ForgeRegistries.ITEMS.containsKey(id)) {
            return Items.AIR;
        }
        Item i = ForgeRegistries.ITEMS.getValue(id);
        return i == null ? Items.AIR : i;
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext ctx) {
        Item chosen = find(item);
        if (chosen == Items.AIR) {
            chosen = find(fallback);
        }
        return chosen == Items.AIR ? ItemStack.EMPTY : new ItemStack(chosen, stack.getCount());
    }

    @Override
    public LootItemFunctionType getType() {
        return ModLoot.OPTIONAL_ITEM.get();
    }

    public static class Serializer extends LootItemConditionalFunction.Serializer<OptionalItemFunction> {
        @Override
        public void serialize(JsonObject json, OptionalItemFunction f, JsonSerializationContext ctx) {
            super.serialize(json, f, ctx);
            json.addProperty("item", f.item.toString());
            if (f.fallback != null) {
                json.addProperty("sino", f.fallback.toString());
            }
        }

        @Override
        public OptionalItemFunction deserialize(JsonObject json, JsonDeserializationContext ctx, LootItemCondition[] conditions) {
            ResourceLocation item = new ResourceLocation(GsonHelper.getAsString(json, "item"));
            ResourceLocation fallback = json.has("sino") ? new ResourceLocation(GsonHelper.getAsString(json, "sino")) : null;
            return new OptionalItemFunction(conditions, item, fallback);
        }
    }
}
