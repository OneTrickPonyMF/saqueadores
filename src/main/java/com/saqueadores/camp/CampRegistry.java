package com.saqueadores.camp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Campamentos del mundo (cargados o no), por clave "dimensión|posición del núcleo". */
public final class CampRegistry {
    public static final class Camp {
        public final String type;
        public boolean initialized;
        public int alive;
        /** Hora del día en que quedó vacío; -1 si tiene gente. */
        public long emptySince = -1;
        /** Posiciones (BlockPos.asLong) de los cofres y barriles con botín. */
        public List<Long> chests = new ArrayList<>();

        public Camp(String type) {
            this.type = type;
        }
    }

    private final Map<String, Camp> camps = new LinkedHashMap<>();

    public Camp getOrCreate(String key, String type) {
        return camps.computeIfAbsent(key, k -> new Camp(type));
    }

    public Camp get(String key) {
        return camps.get(key);
    }

    public void put(String key, Camp camp) {
        camps.put(key, camp);
    }

    public void populated(String key, int members, List<Long> chests) {
        Camp c = camps.get(key);
        if (c != null) {
            c.initialized = true;
            c.alive = members;
            c.emptySince = members > 0 ? -1 : c.emptySince;
            c.chests = new ArrayList<>(chests);
        }
    }

    public void repopulated(String key, int members) {
        Camp c = camps.get(key);
        if (c != null) {
            c.alive = members;
            c.emptySince = -1;
        }
    }

    public void memberDied(String key, long now) {
        Camp c = camps.get(key);
        if (c == null || c.alive <= 0) {
            return;
        }
        c.alive--;
        if (c.alive == 0) {
            c.emptySince = now;
        }
    }

    /** No quedó ninguno a la vista (los sacó otro mod o un comando): cuenta como vacío. */
    public void markEmpty(String key, long now) {
        Camp c = camps.get(key);
        if (c != null && c.alive > 0) {
            c.alive = 0;
            c.emptySince = now;
        }
    }

    public int count() {
        return camps.size();
    }

    public Map<String, Camp> all() {
        return Collections.unmodifiableMap(camps);
    }
}
