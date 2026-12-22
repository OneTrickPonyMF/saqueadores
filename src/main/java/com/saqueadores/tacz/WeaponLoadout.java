package com.saqueadores.tacz;

import com.saqueadores.SaqueadoresConfig;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.index.CommonGunIndex;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

/** Arma con la que aparece un saqueador, tomada de las listas de la configuración. */
public final class WeaponLoadout {
    private WeaponLoadout() {}

    /** Tipo al azar según los pesos de la configuración (por defecto la mayoría cuerpo a cuerpo o de corta distancia). */
    public static WeaponClass randomClass(RandomSource r) {
        return pick(r, WeaponClass.values());
    }

    /** Tipo de arma de fuego al azar según los mismos pesos (para el botín). */
    public static WeaponClass randomGunClass(RandomSource r) {
        return pick(r, WeaponClass.GUNS);
    }

    public static int weight(WeaponClass c) {
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        return switch (c) {
            case PISTOLA -> cfg.weightPistola.get();
            case SUBFUSIL -> cfg.weightSubfusil.get();
            case ESCOPETA -> cfg.weightEscopeta.get();
            case RIFLE -> cfg.weightRifle.get();
            case CUERPO_A_CUERPO -> cfg.weightMelee.get();
        };
    }

    private static WeaponClass pick(RandomSource r, WeaponClass[] options) {
        int[] w = new int[options.length];
        for (int i = 0; i < options.length; i++) {
            w[i] = weight(options[i]);
        }
        int total = WeightedPick.total(w);
        if (total <= 0) {
            return options[r.nextInt(options.length)];
        }
        return options[WeightedPick.pick(w, r.nextInt(total))];
    }

    public static List<? extends String> idsFor(WeaponClass c) {
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        return switch (c) {
            case PISTOLA -> cfg.pistolas.get();
            case SUBFUSIL -> cfg.subfusiles.get();
            case ESCOPETA -> cfg.escopetas.get();
            case RIFLE -> cfg.rifles.get();
            case CUERPO_A_CUERPO -> cfg.cuerpoACuerpo.get();
        };
    }

    public static ItemStack create(RandomSource r, WeaponClass c) {
        return c == WeaponClass.CUERPO_A_CUERPO ? createMelee(r, idsFor(c)) : create(r, idsFor(c));
    }

    private static final ResourceLocation LR_MELEE = new ResourceLocation("lrtactical", "melee");
    /** Etiqueta con la que LR Tactical guarda qué arma es su item "melee". */
    private static final String LR_MELEE_TAG = "MeleeWeaponId";

    /**
     * Primera arma cuerpo a cuerpo de la lista (en orden al azar) que existe: un item registrado, o un arma de
     * LR Tactical (su item "melee" con la etiqueta del arma). Si ninguna existe, una espada de hierro.
     */
    public static ItemStack createMelee(RandomSource r, List<? extends String> ids) {
        for (String s : shuffled(r, ids)) {
            ResourceLocation id = ResourceLocation.tryParse(s);
            if (id == null) {
                continue;
            }
            if (ForgeRegistries.ITEMS.containsKey(id)) {
                Item item = ForgeRegistries.ITEMS.getValue(id);
                if (item != null && item != Items.AIR) {
                    return new ItemStack(item);
                }
            }
            if (id.getNamespace().equals(LR_MELEE.getNamespace()) && ForgeRegistries.ITEMS.containsKey(LR_MELEE)) {
                ItemStack stack = new ItemStack(ForgeRegistries.ITEMS.getValue(LR_MELEE));
                stack.getOrCreateTag().putString(LR_MELEE_TAG, id.toString());
                return stack;
            }
        }
        return new ItemStack(Items.IRON_SWORD);
    }

    private static List<String> shuffled(RandomSource r, List<? extends String> ids) {
        List<String> out = new ArrayList<>(ids);
        for (int i = out.size() - 1; i > 0; i--) {
            int j = r.nextInt(i + 1);
            String tmp = out.get(i);
            out.set(i, out.get(j));
            out.set(j, tmp);
        }
        return out;
    }

    /**
     * Primera arma de la lista (en orden al azar) que existe en los packs de TACZ instalados, cargada.
     * Si ninguna existe, una espada de hierro.
     */
    public static ItemStack create(RandomSource r, List<? extends String> ids) {
        for (String s : shuffled(r, ids)) {
            ResourceLocation id = ResourceLocation.tryParse(s);
            if (id == null) {
                continue;
            }
            Optional<CommonGunIndex> index = TimelessAPI.getCommonGunIndex(id);
            if (index.isEmpty()) {
                continue;
            }
            int mag = index.get().getGunData().getAmmoAmount();
            List<FireMode> modes = index.get().getGunData().getFireModeSet();
            FireMode mode = modes == null || modes.isEmpty() ? FireMode.SEMI : modes.get(0);
            ItemStack stack = GunItemBuilder.create()
                    .setId(id)
                    .setAmmoCount(mag)
                    .setAmmoInBarrel(true)
                    .setFireMode(mode)
                    .build();
            if (!stack.isEmpty()) {
                return stack;
            }
        }
        return new ItemStack(Items.IRON_SWORD);
    }
}
