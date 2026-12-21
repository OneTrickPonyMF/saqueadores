package com.saqueadores.awareness;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Sospecha de un saqueador hacia cada jugador, y el estado que resulta.
 * No usa clases de Minecraft: el mundo le avisa lo que ve y oye, y el tiempo que pasó.
 */
public final class SuspicionTracker {

    /** Una posición en el mundo. */
    public record Vec(double x, double y, double z) {}

    private static final class Entry {
        double suspicion;
        AwarenessState state = AwarenessState.TRANQUILO;
        boolean seenThisTick;
        double sinceSeen;
        double sinceStimulus;
        Vec lastPos;
        long order;
    }

    private final AwarenessSettings settings;
    private final Map<UUID, Entry> entries = new HashMap<>();
    private AwarenessState noiseState = AwarenessState.TRANQUILO;
    private double sinceNoise;
    private Vec poi;
    private long counter;

    public SuspicionTracker(AwarenessSettings settings) {
        this.settings = settings;
    }

    public AwarenessSettings settings() {
        return settings;
    }

    private Entry entry(UUID player) {
        return entries.computeIfAbsent(player, k -> new Entry());
    }

    /** El saqueador ve al jugador durante {@code seconds} con la ganancia indicada (puntos por segundo). */
    public void see(UUID player, double gainPerSecond, double seconds, Vec where) {
        if (gainPerSecond <= 0 || seconds < 0) {
            return;
        }
        Entry e = entry(player);
        e.suspicion = Math.min(settings.alertThreshold(), e.suspicion + gainPerSecond * seconds);
        e.seenThisTick = true;
        e.sinceSeen = 0;
        e.sinceStimulus = 0;
        e.lastPos = where;
        e.order = ++counter;
        poi = where;
        promote(e);
    }

    /** Un ruido que no se sabe quién hizo: lleva a SOSPECHA hacia ese lugar, nunca directo a ALERTA. */
    public void hear(Vec where) {
        if (noiseState == AwarenessState.TRANQUILO) {
            noiseState = AwarenessState.SOSPECHA;
        }
        sinceNoise = 0;
        if (target().isEmpty()) {
            poi = where;
        }
    }

    /** El jugador le pegó: ALERTA inmediata hacia él. */
    public void hit(UUID player, Vec where) {
        forceAlert(player, where);
    }

    /** Un compañero avisó dónde está el jugador: ALERTA inmediata. */
    public void alertFromAlly(UUID player, Vec where) {
        forceAlert(player, where);
    }

    private void forceAlert(UUID player, Vec where) {
        Entry e = entry(player);
        e.suspicion = settings.alertThreshold();
        e.state = AwarenessState.ALERTA;
        e.sinceSeen = 0;
        e.sinceStimulus = 0;
        e.lastPos = where;
        e.order = ++counter;
        poi = where;
    }

    private void promote(Entry e) {
        if (e.suspicion >= settings.alertThreshold()) {
            e.state = AwarenessState.ALERTA;
        } else if (e.state == AwarenessState.TRANQUILO && e.suspicion > settings.suspicionThreshold()) {
            e.state = AwarenessState.SOSPECHA;
        }
    }

    /** Pasa el tiempo: baja la sospecha y cumple los plazos de cada estado. */
    public void tick(double seconds) {
        for (Entry e : entries.values()) {
            if (e.state == AwarenessState.ALERTA) {
                if (e.seenThisTick) {
                    e.sinceSeen = 0;
                } else {
                    e.sinceSeen += seconds;
                    if (e.sinceSeen >= settings.searchSeconds()) {
                        e.state = AwarenessState.SOSPECHA;
                        e.suspicion = settings.suspicionThreshold() + 1;
                        e.sinceStimulus = 0;
                    }
                }
            } else {
                if (!e.seenThisTick) {
                    e.suspicion = Math.max(0, e.suspicion - settings.decayPerSecond() * seconds);
                    e.sinceStimulus += seconds;
                }
                promote(e);
                if (e.state == AwarenessState.SOSPECHA && e.sinceStimulus >= settings.suspicionTimeoutSeconds()) {
                    e.state = AwarenessState.TRANQUILO;
                    e.suspicion = Math.min(e.suspicion, settings.suspicionThreshold());
                }
            }
            e.seenThisTick = false;
        }
        if (noiseState == AwarenessState.SOSPECHA) {
            sinceNoise += seconds;
            if (sinceNoise >= settings.suspicionTimeoutSeconds()) {
                noiseState = AwarenessState.TRANQUILO;
            }
        }
    }

    /** Deja de seguir a un jugador (se fue, murió o cambió de dimensión). */
    public void forget(UUID player) {
        entries.remove(player);
    }

    /** Estado general: el más alto entre todos los jugadores y los ruidos. */
    public AwarenessState state() {
        AwarenessState s = noiseState;
        for (Entry e : entries.values()) {
            s = s.max(e.state);
        }
        return s;
    }

    /** Estado hacia un jugador en particular (para el indicador de etapa 2). */
    public AwarenessState stateFor(UUID player) {
        Entry e = entries.get(player);
        return e == null ? AwarenessState.TRANQUILO : e.state;
    }

    public double suspicion(UUID player) {
        Entry e = entries.get(player);
        return e == null ? 0 : e.suspicion;
    }

    public boolean seenThisTick(UUID player) {
        Entry e = entries.get(player);
        return e != null && e.seenThisTick;
    }

    /** Jugador en ALERTA con más sospecha (si empatan, el más reciente). */
    public Optional<UUID> target() {
        UUID best = null;
        Entry bestEntry = null;
        for (Map.Entry<UUID, Entry> me : entries.entrySet()) {
            Entry e = me.getValue();
            if (e.state != AwarenessState.ALERTA) {
                continue;
            }
            if (bestEntry == null || e.suspicion > bestEntry.suspicion
                    || (e.suspicion == bestEntry.suspicion && e.order > bestEntry.order)) {
                best = me.getKey();
                bestEntry = e;
            }
        }
        return Optional.ofNullable(best);
    }

    /** Lugar a revisar o buscar: donde se vio al objetivo, o el último estímulo. */
    public Optional<Vec> pointOfInterest() {
        Optional<UUID> t = target();
        if (t.isPresent()) {
            Vec last = entries.get(t.get()).lastPos;
            if (last != null) {
                return Optional.of(last);
            }
        }
        return Optional.ofNullable(poi);
    }

    /** Jugadores que se están siguiendo (para que el mundo pueda olvidar a los que ya no están). */
    public java.util.Set<UUID> trackedPlayers() {
        return java.util.Collections.unmodifiableSet(entries.keySet());
    }
}
