package com.saqueadores.voice;

import java.util.Map;

/** Cuántos audios hay por situación. Generado por tools/gen_voces.py: no editar a mano. */
public final class VoiceCatalog {
    public static final Map<Situation, Integer> COUNTS = Map.ofEntries(
            Map.entry(Situation.CHARLA, 0),
            Map.entry(Situation.SOSPECHA, 0),
            Map.entry(Situation.FALSA_ALARMA, 0),
            Map.entry(Situation.CONTACTO, 6),
            Map.entry(Situation.COMBATE, 3),
            Map.entry(Situation.RECARGA, 0),
            Map.entry(Situation.GRANADA, 1),
            Map.entry(Situation.HERIDO, 0),
            Map.entry(Situation.COMPANERO_CAIDO, 0),
            Map.entry(Situation.MUERTE, 2),
            Map.entry(Situation.TE_MATO, 0));

    private VoiceCatalog() {}

    public static int count(Situation s) {
        return COUNTS.getOrDefault(s, 0);
    }
}
