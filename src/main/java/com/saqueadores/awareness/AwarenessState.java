package com.saqueadores.awareness;

/** Estado de alerta de un saqueador, de menor a mayor. */
public enum AwarenessState {
    TRANQUILO,
    SOSPECHA,
    ALERTA;

    public AwarenessState max(AwarenessState other) {
        return other.ordinal() > ordinal() ? other : this;
    }
}
