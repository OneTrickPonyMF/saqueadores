package com.saqueadores.awareness;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Decide el indicador que ve cada jugador sobre un saqueador.
 * <ul>
 *   <li>Sospecha hacia ese jugador: "?" lleno según la sospecha (sospecha / umbral de alerta).</li>
 *   <li>Al pasar a alerta hacia ese jugador: "!" durante unos segundos; después nada (en combate no hay indicador).</li>
 *   <li>Sospecha de otra cosa (un ruido u otro jugador) y tranquilo con este jugador: "?" vacío.</li>
 * </ul>
 */
public final class IndicatorTracker {
    /** Cada cuántos ticks se vuelve a mandar un indicador visible, por si el cliente lo perdió. */
    public static final int RESEND_TICKS = 40;
    private static final float MIN_FILL_CHANGE = 0.05f;

    private static final class Entry {
        AwarenessState last = AwarenessState.TRANQUILO;
        double exclaimLeft;
    }

    private final double alertSeconds;
    private final Map<UUID, Entry> entries = new HashMap<>();

    public IndicatorTracker(double alertSeconds) {
        this.alertSeconds = alertSeconds;
    }

    /**
     * @param own       estado del saqueador hacia este jugador
     * @param suspicion sospecha hacia este jugador
     * @param overall   estado general del saqueador (el más alto entre todos los jugadores y los ruidos)
     * @param seconds   tiempo desde la llamada anterior
     */
    public Indicator update(UUID player, AwarenessState own, double suspicion, double alertThreshold,
                            AwarenessState overall, double seconds) {
        Entry e = entries.computeIfAbsent(player, k -> new Entry());
        Indicator result;
        if (own == AwarenessState.ALERTA) {
            if (e.last != AwarenessState.ALERTA) {
                e.exclaimLeft = alertSeconds;
            } else {
                e.exclaimLeft -= seconds;
            }
            result = e.exclaimLeft > 1e-9 ? Indicator.ALERTA : Indicator.NONE;
        } else if (own == AwarenessState.SOSPECHA) {
            float fill = (float) Math.max(0, Math.min(1, suspicion / alertThreshold));
            result = new Indicator(Indicator.Kind.SOSPECHA, fill);
        } else if (overall == AwarenessState.SOSPECHA) {
            result = new Indicator(Indicator.Kind.SOSPECHA, 0f);
        } else {
            result = Indicator.NONE;
        }
        e.last = own;
        return result;
    }

    public void forget(UUID player) {
        entries.remove(player);
    }

    /** Olvida a los jugadores que no están en la lista (se fueron del mundo). */
    public void retainOnly(java.util.Set<UUID> players) {
        entries.keySet().retainAll(players);
    }

    /** Si hay que mandarle al jugador el indicador nuevo ({@code last} es null si nunca se le mandó nada). */
    public static boolean needsSend(Indicator last, Indicator now, int ticksSinceSent) {
        if (last == null) {
            return now.kind() != Indicator.Kind.NONE;
        }
        if (last.kind() != now.kind()) {
            return true;
        }
        if (now.kind() == Indicator.Kind.NONE) {
            return false;
        }
        return Math.abs(last.fill() - now.fill()) >= MIN_FILL_CHANGE - 1e-6 || ticksSinceSent >= RESEND_TICKS;
    }
}
