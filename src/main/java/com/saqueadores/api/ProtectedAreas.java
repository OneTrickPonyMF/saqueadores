package com.saqueadores.api;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Zonas donde los saqueadores no eligen jugadores como objetivo ni mandan patrullas. Otros mods (por ejemplo los
 * puestos de comercio de Vectorga) registran acá sus zonas; Saqueadores no sabe quién las registra.
 */
public final class ProtectedAreas {
    /** {@code level} es el {@code Level} de Minecraft (Object para que esta clase no dependa del juego). */
    @FunctionalInterface
    public interface Area {
        boolean contains(Object level, double x, double y, double z);
    }

    private static final Map<String, Area> AREAS = new ConcurrentHashMap<>();

    private ProtectedAreas() {}

    /** Registra (o reemplaza) una zona con ese id. */
    public static void register(String id, Area area) {
        AREAS.put(id, area);
    }

    public static void unregister(String id) {
        AREAS.remove(id);
    }

    public static boolean isProtected(Object level, double x, double y, double z) {
        for (Area a : AREAS.values()) {
            if (a.contains(level, x, y, z)) {
                return true;
            }
        }
        return false;
    }
}
