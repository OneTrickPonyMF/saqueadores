package com.saqueadores.tacz;

/** Tipo de arma del saqueador y la distancia a la que prefiere pelear (en bloques). */
public enum WeaponClass {
    PISTOLA(4, 20),
    SUBFUSIL(4, 24),
    ESCOPETA(2, 10),
    RIFLE(8, 40);

    public final int minRange;
    public final int maxRange;

    WeaponClass(int minRange, int maxRange) {
        this.minRange = minRange;
        this.maxRange = maxRange;
    }
}
