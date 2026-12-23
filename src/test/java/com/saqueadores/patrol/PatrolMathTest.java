package com.saqueadores.patrol;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PatrolMathTest {
    @Test
    public void onePatrolEveryThreePlayersCappedAtSix() {
        assertEquals(0, PatrolMath.targetPatrols(0, 3, 6));
        assertEquals(1, PatrolMath.targetPatrols(1, 3, 6));
        assertEquals(1, PatrolMath.targetPatrols(3, 3, 6));
        assertEquals(2, PatrolMath.targetPatrols(4, 3, 6));
        assertEquals(6, PatrolMath.targetPatrols(50, 3, 6));
        assertEquals(0, PatrolMath.targetPatrols(10, 3, 0));
    }

    @Test
    public void ringPointStaysBetweenMinAndMax() {
        for (double a = 0; a < 1; a += 0.1) {
            for (double d = 0; d < 1; d += 0.1) {
                double[] p = PatrolMath.ringOffset(a, d, 48, 96);
                double dist = Math.hypot(p[0], p[1]);
                assertTrue("distancia " + dist, dist >= 48 - 1e-9 && dist <= 96 + 1e-9);
            }
        }
    }

    @Test
    public void sizeBetweenMinAndMax() {
        assertEquals(2, PatrolMath.size(0.0, 2, 4));
        assertEquals(4, PatrolMath.size(0.999, 2, 4));
        assertEquals(3, PatrolMath.size(0.5, 3, 3));
        assertEquals("min y max al revés se ordenan", 3, PatrolMath.size(0.5, 4, 2));
    }

    @Test
    public void firstAllowedSkipsBlockedCandidates() {
        int[] calls = {0};
        double[] got = PatrolMath.firstAllowed(8, i -> new double[]{calls[0]++, 0}, c -> c[0] < 3);
        org.junit.Assert.assertArrayEquals(new double[]{3, 0}, got, 1e-9);
    }

    @Test
    public void firstAllowedGivesNullWhenAllBlocked() {
        org.junit.Assert.assertNull(PatrolMath.firstAllowed(8, i -> new double[]{i, 0}, c -> true));
    }
}
