package com.saqueadores.patrol;

import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Guarda en el mundo (Overworld) el registro de patrullas. */
public final class PatrolData extends SavedData {
    private static final String NAME = "saqueadores_patrullas";
    private final PatrolRegistry registry = new PatrolRegistry();

    public static PatrolData get(ServerLevel anyLevel) {
        return anyLevel.getServer().overworld().getDataStorage()
                .computeIfAbsent(PatrolData::load, PatrolData::new, NAME);
    }

    /** Hora del registro: siempre la del Overworld. */
    public static long now(ServerLevel anyLevel) {
        return anyLevel.getServer().overworld().getGameTime();
    }

    private static PatrolData load(CompoundTag tag) {
        PatrolData d = new PatrolData();
        ListTag list = tag.getList("Patrullas", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            d.registry.register(c.getUUID("Id"), c.getInt("Vivos"), c.getLong("Contacto"));
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Map.Entry<UUID, PatrolRegistry.Entry> e : registry.entries()) {
            CompoundTag c = new CompoundTag();
            c.putUUID("Id", e.getKey());
            c.putInt("Vivos", e.getValue().alive);
            c.putLong("Contacto", e.getValue().lastContact);
            list.add(c);
        }
        tag.put("Patrullas", list);
        return tag;
    }

    /** Solo lectura: para cambiar algo usar los métodos de abajo, que marcan los datos para guardar. */
    public PatrolRegistry registry() {
        return registry;
    }

    public void register(UUID id, int members, long now) {
        registry.register(id, members, now);
        setDirty();
    }

    public void touch(UUID id, long now) {
        registry.touch(id, now);
        setDirty();
    }

    public void memberDied(UUID id) {
        registry.memberDied(id);
        setDirty();
    }

    public void remove(UUID id) {
        registry.remove(id);
        setDirty();
    }

    public int pruneExpired(long now, long timeout) {
        int n = registry.pruneExpired(now, timeout);
        if (n > 0) {
            setDirty();
        }
        return n;
    }

    /** Solo para las pruebas. */
    public void setLastContact(UUID id, long tick) {
        registry.setLastContact(id, tick);
        setDirty();
    }
}
