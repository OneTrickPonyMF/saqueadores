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
    /** Después del alivio de curado, cuánto tiempo no vuelve el quejido de poca vida. */
    private static final double QUIET_AFTER_HEAL = 10.0;

    private final double lowFraction;
    private Snapshot prev;
    private boolean low;
    private double quietLeft;

    public InjuryTracker(double lowFraction) {
        this.lowFraction = lowFraction;
    }

    /**
     * Si en la última foto estaba vivo y con poca vida. No cuenta mientras se cura con venda, curita o morfina, ni
     * durante unos segundos después del alivio de curado (así el alivio corta el quejido).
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
        quietLeft = Math.max(0, quietLeft - seconds);
        PlayerSound sound = decide(now);
        if (sound == PlayerSound.CURADO) {
            quietLeft = QUIET_AFTER_HEAL;
        }
        boolean beingHealed = now.firstAid() && (now.healers() > 0 || now.morphine());
        low = now.alive() && now.healthFraction() < lowFraction && !beingHealed && quietLeft <= 1e-9;
        return sound;
    }

    private PlayerSound decide(Snapshot now) {
        if (!now.alive()) {
            prev = null;
            quietLeft = 0;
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
