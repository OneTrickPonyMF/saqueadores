package com.saqueadores.patrol;

import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Patrullas vivas en el mundo, estén cargadas o no: cuántos integrantes quedan y cuándo tuvieron contacto con un
 * jugador por última vez. Es la que manda: un integrante cuya patrulla no está acá desaparece al cargarse.
 */
public final class PatrolRegistry {
    public static final class Entry {
        public long lastContact;
        public int alive;

        public Entry(long lastContact, int alive) {
            this.lastContact = lastContact;
            this.alive = alive;
        }
    }

    private final Map<UUID, Entry> patrols = new HashMap<>();

    public void register(UUID id, int members, long now) {
        patrols.put(id, new Entry(now, members));
    }

    /** Hubo contacto con un jugador. */
    public void touch(UUID id, long now) {
        Entry e = patrols.get(id);
        if (e != null) {
            e.lastContact = now;
        }
    }

    public void memberDied(UUID id) {
        Entry e = patrols.get(id);
        if (e != null && --e.alive <= 0) {
            patrols.remove(id);
        }
    }

    public void remove(UUID id) {
        patrols.remove(id);
    }

    public boolean contains(UUID id) {
        return patrols.containsKey(id);
    }

    public int alive(UUID id) {
        Entry e = patrols.get(id);
        return e == null ? 0 : e.alive;
    }

    public int count() {
        return patrols.size();
    }

    /** Pasaron más de {@code timeout} ticks sin contacto (o la patrulla no existe). */
    public boolean isExpired(UUID id, long now, long timeout) {
        Entry e = patrols.get(id);
        if (e != null) {
            clampFuture(e, now);
        }
        return e == null || now - e.lastContact > timeout;
    }

    /** Un contacto "en el futuro" (el mundo volvió a una hora anterior) cuenta como ahora. */
    private static void clampFuture(Entry e, long now) {
        if (e.lastContact > now) {
            e.lastContact = now;
        }
    }

    /** Borra las patrullas vencidas (también las que no están cargadas) y dice cuántas borró. */
    public int pruneExpired(long now, long timeout) {
        int n = 0;
        for (Iterator<Entry> it = patrols.values().iterator(); it.hasNext(); ) {
            Entry e = it.next();
            clampFuture(e, now);
            if (now - e.lastContact > timeout) {
                it.remove();
                n++;
            }
        }
        return n;
    }

    public Set<Map.Entry<UUID, Entry>> entries() {
        return Collections.unmodifiableSet(patrols.entrySet());
    }

    /** Solo para las pruebas. */
    public void setLastContact(UUID id, long tick) {
        Entry e = patrols.get(id);
        if (e != null) {
            e.lastContact = tick;
        }
    }
}
