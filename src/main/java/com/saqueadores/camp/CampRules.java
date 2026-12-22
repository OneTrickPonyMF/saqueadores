package com.saqueadores.camp;

/** Reglas de los campamentos, sin clases de Minecraft. */
public final class CampRules {
    public static final long DAY_TICKS = 24000;

    private CampRules() {}

    /**
     * Si un campamento vacío vuelve a poblarse.
     *
     * @param emptySince hora del día (en ticks, sin dar la vuelta) en que murió el último; -1 si tiene gente
     */
    public static boolean shouldRepopulate(long emptySince, long now, int days, boolean playerNear, boolean bed,
                                           boolean claimed) {
        return emptySince >= 0 && now - emptySince >= days * DAY_TICKS && !playerNear && !bed && !claimed;
    }

    /** Mitad (redondeando para arriba) guardias, el resto sentados en la fogata. */
    public static CampRole roleFor(int index, int total) {
        int guards = (total + 1) / 2;
        return index < guards ? CampRole.GUARDIA : CampRole.SENTADO;
    }

    /** Lugar del asiento {@code seat} de {@code seats} alrededor de la fogata, a {@code radius} bloques. */
    public static double[] seatOffset(int seat, int seats, double radius) {
        double angle = Math.PI * 2 * seat / Math.max(1, seats);
        return new double[] {Math.cos(angle) * radius, Math.sin(angle) * radius};
    }
}
