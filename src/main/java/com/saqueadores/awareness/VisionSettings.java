package com.saqueadores.awareness;

/**
 * Números de la vista del saqueador. Valores por defecto del documento de diseño.
 *
 * @param coneDegrees        ancho total del cono de visión (110°)
 * @param dayRange           distancia máxima con luz 15 (48 bloques)
 * @param darkRange          distancia máxima con luz 0 (12 bloques)
 * @param crouchFactor       multiplicador si el jugador está agachado (0,5)
 * @param sprintFactor       multiplicador si el jugador corre (2)
 * @param baseGainPerSecond  sospecha por segundo con el jugador pegado y centrado (60)
 * @param partialCoverFactor multiplicador si se lo ve a través de vidrio u hojas (0,5)
 */
public record VisionSettings(double coneDegrees, double dayRange, double darkRange, double crouchFactor,
                             double sprintFactor, double baseGainPerSecond, double partialCoverFactor) {
    public static VisionSettings defaults() {
        return new VisionSettings(110, 48, 12, 0.5, 2.0, 60, 0.5);
    }
}
