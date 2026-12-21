package com.saqueadores.voice;

import com.saqueadores.awareness.AwarenessState;
import java.util.Optional;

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

    /** Pasó la espera desde la última vez. */
    public static boolean ready(long now, long lastTime, long cooldownTicks) {
        return now - lastTime >= cooldownTicks;
    }
}
