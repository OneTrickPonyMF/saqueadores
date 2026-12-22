package com.saqueadores.player;

/**
 * Decide qué sonido hace un jugador según cómo está su cuerpo. No usa clases de Minecraft: el servidor le pasa una
 * foto del estado cada medio segundo. Devuelve a lo sumo un sonido por foto (parte rota, después curado, después
 * poca vida).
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

    private static final double FIRST_LOW_DELAY = 2.0;
    private static final double AFTER_OTHER_SOUND = 3.0;
    private static final double VANILLA_HEAL_JUMP = 0.2;

    private final double lowFraction;
    private final double minInterval;
    private final double maxInterval;
    private Snapshot prev;
    private double lowTimer;

    public InjuryTracker(double lowFraction, double minInterval, double maxInterval) {
        this.lowFraction = lowFraction;
        this.minInterval = minInterval;
        this.maxInterval = Math.max(minInterval, maxInterval);
    }

    /**
     * @param seconds    tiempo desde la foto anterior
     * @param randomUnit número al azar en [0, 1) para la espera hasta el próximo quejido
     * @return el sonido a reproducir, o null
     */
    public PlayerSound update(Snapshot now, double seconds, double randomUnit) {
        if (!now.alive()) {
            prev = null;
            return null;
        }
        Snapshot before = prev;
        prev = now;
        if (before == null) {
            lowTimer = FIRST_LOW_DELAY;
            return null;
        }
        boolean low = now.healthFraction() < lowFraction;
        boolean wasLow = before.healthFraction() < lowFraction;
        if (low && !wasLow) {
            lowTimer = FIRST_LOW_DELAY;
        } else if (low) {
            lowTimer -= seconds;
        }

        PlayerSound sound = null;
        if (now.brokenParts() > before.brokenParts()) {
            sound = PlayerSound.PARTE_ROTA;
        } else if (healed(before, now)) {
            sound = PlayerSound.CURADO;
        } else if (low && lowTimer <= 1e-9) {
            sound = PlayerSound.POCA_VIDA;
            lowTimer = minInterval + (maxInterval - minInterval) * randomUnit;
        }
        if (sound != null && sound != PlayerSound.POCA_VIDA) {
            lowTimer = Math.max(lowTimer, AFTER_OTHER_SOUND);
        }
        return sound;
    }

    private static boolean healed(Snapshot before, Snapshot now) {
        if (now.firstAid()) {
            return now.healers() > before.healers() || (now.morphine() && !before.morphine());
        }
        return now.healthFraction() - before.healthFraction() >= VANILLA_HEAL_JUMP - 1e-9;
    }
}
