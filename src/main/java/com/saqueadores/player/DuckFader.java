package com.saqueadores.player;

/** Baja y sube de a poco el volumen del resto de los sonidos mientras el jugador se está muriendo. */
public final class DuckFader {
    private static final float MIN = 0.05f;
    private final int fadeTicks;
    private float factor = 1f;

    /** @param fadeTicks ticks que tarda en ir de volumen normal a bajo (y al revés) */
    public DuckFader(int fadeTicks) {
        this.fadeTicks = Math.max(1, fadeTicks);
    }

    public float factor() {
        return factor;
    }

    /**
     * @param dying si el jugador se está muriendo
     * @param level volumen del resto mientras se muere (0 a 1)
     * @return true si el volumen cambió en este tick (hay que actualizar los sonidos que ya suenan)
     */
    public boolean tick(boolean dying, float level) {
        float low = Math.max(MIN, Math.min(1f, level));
        float target = dying ? low : 1f;
        float step = (1f - low) / fadeTicks;
        if (step <= 0) {
            step = 1f;
        }
        float before = factor;
        if (factor > target) {
            factor = Math.max(target, factor - step);
        } else if (factor < target) {
            factor = Math.min(target, factor + step);
        }
        return factor != before;
    }
}
