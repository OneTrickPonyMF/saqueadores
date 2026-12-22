package com.saqueadores.player;

/**
 * Decide qué le pasa a un jugador según cómo está su cuerpo. No usa clases de Minecraft: el servidor le pasa una
 * foto del estado cada medio segundo. Dice si tiene poca vida (el cliente hace sonar el quejido, ver
 * {@link BreathingLoop}) y devuelve a lo sumo un sonido suelto por foto: parte rota, o el alivio de curado cuando
 * deja de tener poca vida (pasó el umbral o tomó morfina).
 */
public final class InjuryTracker {
    /**
     * @param healthFraction vida total actual / máxima (0 a 1)
     * @param brokenParts    partes no vitales en 0 (solo First Aid)
     * @param healers        partes que se están curando con venda o curita (solo First Aid)
     * @param morphine       tiene morfina activa (solo First Aid)
     * @param firstAid       si los datos vienen de First Aid (la morfina solo existe ahí)
     */
    public record Snapshot(double healthFraction, int brokenParts, int healers, boolean morphine, boolean alive,
                           boolean firstAid) {}


    private final double lowFraction;
    private Snapshot prev;
    private boolean low;

    public InjuryTracker(double lowFraction) {
        this.lowFraction = lowFraction;
    }

    /** Si en la última foto estaba vivo y con poca vida (con morfina no cuenta; con venda o curita sí). */
    public boolean isLow() {
        return low;
    }

    /**
     * @param seconds    tiempo desde la foto anterior (no se usa; queda para cuando haga falta)
     * @param randomUnit número al azar en [0, 1) (no se usa; queda para cuando haga falta)
     * @return el sonido suelto a reproducir, o null
     */
    public PlayerSound update(Snapshot now, double seconds, double randomUnit) {
        boolean wasLow = low;
        low = now.alive() && now.healthFraction() < lowFraction && !(now.firstAid() && now.morphine());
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
        if (wasLow && !low) {
            return PlayerSound.CURADO;
        }
        return null;
    }
}
