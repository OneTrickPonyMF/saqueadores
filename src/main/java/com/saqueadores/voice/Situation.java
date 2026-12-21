package com.saqueadores.voice;

/** Situaciones en las que habla un saqueador; cada una es una carpeta de audios. */
public enum Situation {
    CHARLA,
    SOSPECHA,
    FALSA_ALARMA,
    CONTACTO,
    COMBATE,
    RECARGA,
    GRANADA,
    HERIDO,
    COMPANERO_CAIDO,
    MUERTE,
    TE_MATO;

    /** Nombre usado en los sonidos y subtítulos: {@code voz.<id>.<n>}. */
    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Las situaciones de combate se oyen más lejos. */
    public boolean loud() {
        return this == CONTACTO || this == COMBATE || this == GRANADA;
    }
}
