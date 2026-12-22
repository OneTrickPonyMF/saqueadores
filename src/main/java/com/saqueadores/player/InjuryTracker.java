package com.saqueadores.player;

/**
 * Decide qué le pasa a un jugador según cómo está su cuerpo. No usa clases de Minecraft: el servidor le pasa una
 * foto del estado cada medio segundo. Devuelve a lo sumo un sonido suelto por foto (parte rota, si no curado), y
 * dice si tiene poca vida (eso lo hace sonar el cliente, uno detrás del otro, ver {@link BreathingLoop}).
 */
public final class InjuryTracker {
    /**
     * @param healthFraction vida total actual / máxima (0 a 1)
     * @param brokenParts    partes no vitales en 0 (solo First Aid)
     * @param healers        partes que se están curando con venda o curita (solo First Aid)
     * @param morphine       tiene morfina activa (solo First Aid)
     * @param firstAid       si los datos vienen de First Aid; si no, "curado" es una subida grande de vida
     */
    public record Snapshot(double healthFraction, int brokenParts, int healers, boolean morphine, boolean alive,
                           boolean firstAid) {}

    private static final double VANILLA_HEAL_JUMP = 0.2;

    private final double lowFraction;
    private Snapshot prev;
    private boolean low;

    public InjuryTracker(double lowFraction) {
        this.lowFraction = lowFraction;
    }

    /**
     * Si en la última foto estaba vivo y con poca vida. Con morfina no cuenta. Con venda o curita sí: el alivio de
     * curado solo corta el audio que suena en ese momento (lo hace el cliente, ver {@link BreathingLoop#interrupt}).
     */
    public boolean isLow() {
        return low;
    }

    /**
     * @param seconds    tiempo desde la foto anterior (no se usa; queda para cuando haga falta)
     * @param randomUnit número al azar en [0, 1) (no se usa; queda para cuando haga falta)
     * @return el sonido suelto a reproducir, o null
     */
    public PlayerSound update(Snapshot now, double seconds, double randomUnit) {
        PlayerSound sound = decide(now);
        low = now.alive() && now.healthFraction() < lowFraction && !(now.firstAid() && now.morphine());
        return sound;
    }

    private PlayerSound decide(Snapshot now) {
        if (!now.alive()) {
            prev = null;
            return null;
        }
        Snapshot before = prev;
        prev = now;
        if (before == null) {
            return null;
        }
        if (now.brokenParts() > before.brokenParts()) {
            return PlayerSound.PARTE_ROTA;
        }
        if (healed(before, now)) {
            return PlayerSound.CURADO;
        }
        return null;
    }

    private static boolean healed(Snapshot before, Snapshot now) {
        if (now.firstAid()) {
            return now.healers() > before.healers() || (now.morphine() && !before.morphine());
        }
        return now.healthFraction() - before.healthFraction() >= VANILLA_HEAL_JUMP - 1e-9;
    }
}
