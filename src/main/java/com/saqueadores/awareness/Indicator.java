package com.saqueadores.awareness;

/**
 * Lo que un jugador ve arriba de un saqueador: nada, un "?" que se llena con la sospecha, o un "!" de alerta.
 *
 * @param fill cuánto está lleno el "?" (0 a 1); 0 en los otros casos
 */
public record Indicator(Kind kind, float fill) {
    public enum Kind { NONE, SOSPECHA, ALERTA }

    public static final Indicator NONE = new Indicator(Kind.NONE, 0f);
    public static final Indicator ALERTA = new Indicator(Kind.ALERTA, 0f);
}
