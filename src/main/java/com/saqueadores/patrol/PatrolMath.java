package com.saqueadores.patrol;

/** Cuentas de las patrullas, sin clases de Minecraft. */
public final class PatrolMath {
    private PatrolMath() {}

    /** Patrullas que tiene que haber: una cada {@code playersPerPatrol} jugadores (redondeando hacia arriba), con tope. */
    public static int targetPatrols(int players, int playersPerPatrol, int cap) {
        if (players <= 0 || cap <= 0) {
            return 0;
        }
        int per = Math.max(1, playersPerPatrol);
        return Math.min(cap, (players + per - 1) / per);
    }

    /**
     * Desplazamiento (x, z) a una distancia entre {@code min} y {@code max}.
     *
     * @param angleUnit número al azar en [0, 1) para el ángulo
     * @param distUnit  número al azar en [0, 1) para la distancia
     */
    public static double[] ringOffset(double angleUnit, double distUnit, double min, double max) {
        double angle = angleUnit * Math.PI * 2;
        double hi = Math.max(min, max);
        double dist = min + (hi - min) * distUnit;
        return new double[] {Math.cos(angle) * dist, Math.sin(angle) * dist};
    }

    /** Cantidad de integrantes entre {@code min} y {@code max} (incluidos), con {@code unit} al azar en [0, 1). */
    public static int size(double unit, int min, int max) {
        int lo = Math.min(min, max);
        int hi = Math.max(min, max);
        return lo + Math.min(hi - lo, (int) Math.floor(unit * (hi - lo + 1)));
    }

    /** El primer candidato (de {@code tries}) que no está bloqueado, o null si todos lo están. */
    public static double[] firstAllowed(int tries, java.util.function.IntFunction<double[]> candidate,
                                        java.util.function.Predicate<double[]> blocked) {
        for (int i = 0; i < tries; i++) {
            double[] c = candidate.apply(i);
            if (!blocked.test(c)) {
                return c;
            }
        }
        return null;
    }
}
