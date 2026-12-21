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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Arma con la que aparece un saqueador, tomada de las listas de la configuración. */
public final class WeaponLoadout {
    private WeaponLoadout() {}

    /** Tipo al azar: pistola 35 %, subfusil 25 %, escopeta 20 %, rifle 20 %. */
    public static WeaponClass randomClass(RandomSource r) {
        int n = r.nextInt(100);
        if (n < 35) return WeaponClass.PISTOLA;
        if (n < 60) return WeaponClass.SUBFUSIL;
        if (n < 80) return WeaponClass.ESCOPETA;
        return WeaponClass.RIFLE;
    }

    public static List<? extends String> idsFor(WeaponClass c) {
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        return switch (c) {
            case PISTOLA -> cfg.pistolas.get();
            case SUBFUSIL -> cfg.subfusiles.get();
            case ESCOPETA -> cfg.escopetas.get();
            case RIFLE -> cfg.rifles.get();
        };
    }

    public static ItemStack create(RandomSource r, WeaponClass c) {
        return create(r, idsFor(c));
    }

    /**
     * Primera arma de la lista (en orden al azar) que existe en los packs de TACZ instalados, cargada.
     * Si ninguna existe, una espada de hierro.
     */
    public static ItemStack create(RandomSource r, List<? extends String> ids) {
        List<String> shuffled = new ArrayList<>(ids);
        for (int i = shuffled.size() - 1; i > 0; i--) {
            int j = r.nextInt(i + 1);
            String tmp = shuffled.get(i);
            shuffled.set(i, shuffled.get(j));
            shuffled.set(j, tmp);
        }
        for (String s : shuffled) {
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
