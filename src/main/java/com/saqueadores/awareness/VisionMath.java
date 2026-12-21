package com.saqueadores.awareness;

/** Cuánto sube la sospecha por segundo según dónde está el jugador respecto del saqueador. */
public final class VisionMath {
    private VisionMath() {}

    /** Distancia máxima de vista según la luz donde está el jugador (0 a 15), lineal entre oscuridad y día. */
    public static double effectiveRange(VisionSettings s, double lightLevel) {
        double l = Math.max(0, Math.min(15, lightLevel));
        return s.darkRange() + (s.dayRange() - s.darkRange()) * (l / 15.0);
    }

    /**
     * @param angleFromForwardDeg ángulo entre hacia dónde mira el saqueador y el jugador
     * @param distance            distancia entre los ojos de ambos
     * @param lightLevel          luz en la posición del jugador (0 a 15)
     * @return sospecha por segundo; 0 si queda fuera del cono o del alcance
     */
    public static double gainPerSecond(VisionSettings s, double angleFromForwardDeg, double distance, double lightLevel,
                                       boolean crouching, boolean sprinting, boolean partialCover) {
        double half = s.coneDegrees() / 2.0;
        double angle = Math.abs(angleFromForwardDeg);
        if (angle > half) {
            return 0;
        }
        double range = effectiveRange(s, lightLevel);
        if (distance >= range) {
            return 0;
        }
        double closeness = 1.0 - distance / range;
        double centrality = 1.0 - (angle / half) * 0.5;
        double stance = crouching ? s.crouchFactor() : (sprinting ? s.sprintFactor() : 1.0);
        double cover = partialCover ? s.partialCoverFactor() : 1.0;
        return s.baseGainPerSecond() * closeness * centrality * stance * cover;
    }
}
