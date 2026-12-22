package com.saqueadores.camp;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Guarda en el mundo (Overworld) el registro de campamentos. */
public final class CampData extends SavedData {
    private static final String NAME = "saqueadores_campamentos";
    private final CampRegistry registry = new CampRegistry();

    public static CampData get(ServerLevel anyLevel) {
        return anyLevel.getServer().overworld().getDataStorage().computeIfAbsent(CampData::load, CampData::new, NAME);
    }

    /** Clave de un campamento: dimensión y posición del núcleo. */
    public static String key(ServerLevel level, BlockPos core) {
        return level.dimension().location() + "|" + core.asLong();
    }

    public static String dimensionOf(String key) {
        return key.substring(0, key.indexOf('|'));
    }

    public static BlockPos posOf(String key) {
        return BlockPos.of(Long.parseLong(key.substring(key.indexOf('|') + 1)));
    }

    /** Hora del día del Overworld, sin dar la vuelta (cuenta los días, también los salteados al dormir). */
    public static long now(ServerLevel anyLevel) {
        return anyLevel.getServer().overworld().getDayTime();
    }

    private static CampData load(CompoundTag tag) {
        CampData d = new CampData();
        ListTag list = tag.getList("Campamentos", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            CampRegistry.Camp camp = new CampRegistry.Camp(c.getString("Tipo"));
            camp.initialized = c.getBoolean("Iniciado");
            camp.alive = c.getInt("Vivos");
            camp.emptySince = c.getLong("VacioDesde");
            List<Long> chests = new ArrayList<>();
            for (long l : c.getLongArray("Cofres")) {
                chests.add(l);
            }
            camp.chests = chests;
            d.registry.put(c.getString("Clave"), camp);
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Map.Entry<String, CampRegistry.Camp> e : registry.all().entrySet()) {
            CampRegistry.Camp camp = e.getValue();
            CompoundTag c = new CompoundTag();
            c.putString("Clave", e.getKey());
            c.putString("Tipo", camp.type);
            c.putBoolean("Iniciado", camp.initialized);
            c.putInt("Vivos", camp.alive);
            c.putLong("VacioDesde", camp.emptySince);
            c.put("Cofres", new LongArrayTag(camp.chests));
            list.add(c);
        }
        tag.put("Campamentos", list);
        return tag;
    }

    /** Solo lectura; para cambiar algo usar los métodos de abajo, que marcan los datos para guardar. */
    public CampRegistry registry() {
        return registry;
    }

    public CampRegistry.Camp getOrCreate(String key, String type) {
        CampRegistry.Camp c = registry.getOrCreate(key, type);
        setDirty();
        return c;
    }

    public void populated(String key, int members, List<Long> chests) {
        registry.populated(key, members, chests);
        setDirty();
    }

    public void repopulated(String key, int members) {
        registry.repopulated(key, members);
        setDirty();
    }

    public void memberDied(String key, long now) {
        registry.memberDied(key, now);
        setDirty();
    }

    public void markEmpty(String key, long now) {
        registry.markEmpty(key, now);
        setDirty();
    }

    /** Solo para pruebas y comandos: cambia desde cuándo está vacío. */
    public void setEmptySince(String key, long since) {
        CampRegistry.Camp c = registry.get(key);
        if (c != null) {
            c.emptySince = since;
            setDirty();
        }
    }
}
