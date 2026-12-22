package com.saqueadores.tacz;

/** Elección al azar con pesos (los pesos negativos cuentan como 0). */
public final class WeightedPick {
    private WeightedPick() {}

    public static int total(int[] weights) {
        int t = 0;
        for (int w : weights) {
            t += Math.max(0, w);
        }
        return t;
    }

    /** Índice elegido para una tirada en [0, total); -1 si todos los pesos son 0. */
    public static int pick(int[] weights, int roll) {
        int acc = 0;
        for (int i = 0; i < weights.length; i++) {
            acc += Math.max(0, weights[i]);
            if (roll < acc) {
                return i;
            }
        }
        return -1;
    }
}
