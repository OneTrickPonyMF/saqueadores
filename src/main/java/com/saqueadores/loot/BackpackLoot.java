package com.saqueadores.loot;

import com.saqueadores.SaqueadoresConfig;
import com.saqueadores.SaqueadoresMod;
import com.saqueadores.entity.SaqueadorEntity;
import com.saqueadores.tacz.WeaponClass;
import com.saqueadores.tacz.WeaponLoadout;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.builder.AttachmentItemBuilder;
import com.tacz.guns.resource.index.CommonGunIndex;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Mochila de Sophisticated Backpacks que llevan los saqueadores y su contenido. Sophisticated Backpacks es opcional:
 * sin él no hay mochila. El contenido se arma al morir (no ocupa nada mientras vive).
 */
public final class BackpackLoot {
    public static final ResourceLocation COMMON_TABLE = new ResourceLocation(SaqueadoresMod.MOD_ID, "mochila/comun");
    private static final String SB = "sophisticatedbackpacks";

    private BackpackLoot() {}

    /** Mochila de cuero (80 %) o de cobre (20 %), o vacío si Sophisticated Backpacks no está instalado. */
    public static ItemStack createBackpack(RandomSource r) {
        String name = r.nextFloat() < 0.2F ? "copper_backpack" : "backpack";
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(SB, name));
        return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    public static boolean isBackpack(ItemStack stack) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return !stack.isEmpty() && id != null && SB.equals(id.getNamespace());
    }

    /** Llena la mochila con el botín. Devuelve cuántos objetos entraron. */
    public static int fill(ServerLevel level, SaqueadorEntity e, ItemStack backpack) {
        IItemHandler handler = backpack.getCapability(ForgeCapabilities.ITEM_HANDLER).orElse(null);
        if (handler == null) {
            return 0;
        }
        int put = 0;
        for (ItemStack stack : generate(level, e)) {
            ItemStack rest = ItemHandlerHelper.insertItemStacked(handler, stack, false);
            if (rest.getCount() < stack.getCount()) {
                put++;
            }
        }
        return put;
    }

    /** Botín: cosas comunes (tabla editable), munición del arma que usaba y, con poca probabilidad, accesorio o arma. */
    public static List<ItemStack> generate(ServerLevel level, SaqueadorEntity e) {
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        RandomSource r = e.getRandom();
        List<ItemStack> out = new ArrayList<>();
        LootTable table = level.getServer().getLootData().getLootTable(COMMON_TABLE);
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, e.position())
                .withOptionalParameter(LootContextParams.THIS_ENTITY, e)
                .create(LootContextParamSets.CHEST);
        out.addAll(table.getRandomItems(params));
        out.addAll(ammo(e, r));
        if (r.nextDouble() < cfg.attachmentChance.get()) {
            randomAttachment(r).ifPresent(out::add);
        }
        if (r.nextDouble() < cfg.extraGunChance.get()) {
            ItemStack gun = WeaponLoadout.create(r, WeaponLoadout.randomClass(r));
            IGun g = IGun.getIGunOrNull(gun);
            if (g != null) {
                g.setCurrentAmmoCount(gun, 0);
                g.setBulletInBarrel(gun, false);
                out.add(gun);
            }
        }
        return out;
    }

    /** Uno o dos cargadores de la munición del arma que tenía (o de un arma al azar si no tenía). */
    static List<ItemStack> ammo(SaqueadorEntity e, RandomSource r) {
        Optional<CommonGunIndex> index = Optional.empty();
        ItemStack hand = e.getMainHandItem();
        IGun g = IGun.getIGunOrNull(hand);
        if (g != null) {
            index = TimelessAPI.getCommonGunIndex(g.getGunId(hand));
        }
        if (index.isEmpty()) {
            for (String s : WeaponLoadout.idsFor(WeaponClass.values()[r.nextInt(WeaponClass.values().length)])) {
                ResourceLocation id = ResourceLocation.tryParse(s);
                if (id != null && (index = TimelessAPI.getCommonGunIndex(id)).isPresent()) {
                    break;
                }
            }
        }
        List<ItemStack> out = new ArrayList<>();
        if (index.isEmpty()) {
            return out;
        }
        ResourceLocation ammoId = index.get().getGunData().getAmmoId();
        int total = Math.max(4, index.get().getGunData().getAmmoAmount()) * (1 + r.nextInt(2));
        while (total > 0) {
            ItemStack stack = AmmoItemBuilder.create().setId(ammoId).setCount(1).build();
            int n = Math.min(total, stack.getMaxStackSize());
            stack.setCount(n);
            out.add(stack);
            total -= n;
        }
        return out;
    }

    static Optional<ItemStack> randomAttachment(RandomSource r) {
        List<ResourceLocation> ids = new ArrayList<>();
        for (Map.Entry<ResourceLocation, ?> entry : TimelessAPI.getAllCommonAttachmentIndex()) {
            ids.add(entry.getKey());
        }
        if (ids.isEmpty()) {
            return Optional.empty();
        }
        ResourceLocation id = ids.get(r.nextInt(ids.size()));
        return Optional.of(AttachmentItemBuilder.create().setId(id).setCount(1).build());
    }
}
