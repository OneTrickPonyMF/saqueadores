package com.saqueadores.awareness;

/**
 * Números que rigen la sospecha. Los valores por defecto son los del documento de diseño.
 *
 * @param suspicionThreshold    sospecha por encima de la cual se pasa a SOSPECHA (30)
 * @param alertThreshold        sospecha a la que se pasa a ALERTA (100)
 * @param decayPerSecond        cuánto baja la sospecha por segundo sin estímulos (8)
 * @param suspicionTimeoutSeconds segundos en SOSPECHA sin estímulos antes de volver a TRANQUILO (25)
 * @param searchSeconds         segundos buscando en ALERTA sin ver al jugador antes de pasar a SOSPECHA (45)
 */
public record AwarenessSettings(double suspicionThreshold, double alertThreshold, double decayPerSecond,
                                double suspicionTimeoutSeconds, double searchSeconds) {
    public static AwarenessSettings defaults() {
        return new AwarenessSettings(30, 100, 8, 25, 45);
    }
}
