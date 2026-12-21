package com.saqueadores.voice;

import com.saqueadores.awareness.AwarenessState;
import java.util.Optional;
import java.util.function.IntUnaryOperator;

/** Reglas de las voces que no dependen de Minecraft. */
public final class VoiceRules {
    private VoiceRules() {}

    /** Qué dice al cambiar de estado. Al bajar de ALERTA a SOSPECHA sigue buscando: no dice nada. */
    public static Optional<Situation> onStateChange(AwarenessState before, AwarenessState after) {
        if (before == after) {
            return Optional.empty();
        }
        if (after == AwarenessState.ALERTA) {
            return Optional.of(Situation.CONTACTO);
        }
        if (before == AwarenessState.TRANQUILO && after == AwarenessState.SOSPECHA) {
            return Optional.of(Situation.SOSPECHA);
        }
        if (before == AwarenessState.SOSPECHA && after == AwarenessState.TRANQUILO) {
            return Optional.of(Situation.FALSA_ALARMA);
        }
        return Optional.empty();
    }

    /**
     * Elige qué audio reproducir: al azar, sin repetir el anterior si hay más de uno.
     *
     * @param rnd recibe n y devuelve un número en [0, n)
     * @return índice en [0, count), o -1 si no hay audios
     */
    public static int pickIndex(int count, int last, IntUnaryOperator rnd) {
        if (count <= 0) {
            return -1;
        }
        if (count == 1) {
            return 0;
        }
        if (last < 0 || last >= count) {
            return rnd.applyAsInt(count);
        }
        int i = rnd.applyAsInt(count - 1);
        return i >= last ? i + 1 : i;
    }

    /** Pasó la espera desde la última vez. */
    public static boolean ready(long now, long lastTime, long cooldownTicks) {
        return now - lastTime >= cooldownTicks;
    }
}
