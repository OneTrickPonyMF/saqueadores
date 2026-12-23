package com.saqueadores.entity.ai;

/**
 * Cuándo volver a calcular el camino hacia el objetivo: cada 4–11 ticks de cerca (como los zombis), menos seguido de
 * lejos, y enseguida si el camino anterior ya terminó. Calcular el camino en cada tick era lo más caro del mod.
 */
public final class RepathTimer {
    private int cooldown;

    /**
     * @param distance   distancia al objetivo
     * @param navDone    si el camino anterior terminó (o no había)
     * @param randomUnit número al azar en [0, 1) para repartir los cálculos entre ticks
     */
    public boolean due(double distance, boolean navDone, double randomUnit) {
        cooldown--;
        if (cooldown > 0 && !navDone) {
            return false;
        }
        cooldown = 4 + (int) (randomUnit * 8);
        if (distance > 32) {
            cooldown += 10;
        } else if (distance > 16) {
            cooldown += 5;
        }
        return true;
    }

    public void reset() {
        cooldown = 0;
    }
}
