package com.saqueadores.player;

import java.util.Locale;

/** Sonidos del jugador herido; cada uno es una carpeta del paquete de voces. */
public enum PlayerSound {
    PARTE_ROTA,
    POCA_VIDA,
    CURADO;

    /** Nombre del sonido: {@code voz.<id>} (y de la carpeta: "jugador parte rota" → jugador_parte_rota). */
    public String id() {
        return "jugador_" + name().toLowerCase(Locale.ROOT);
    }
}
