package com.saqueadores.entity.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RepathTimerTest {
    private int countDue(RepathTimer t, double dist, int ticks) {
        int n = 0;
        for (int i = 0; i < ticks; i++) {
            if (t.due(dist, false, 0)) {
                n++;
            }
        }
        return n;
    }

    @Test
    public void firstCallIsDue() {
        assertTrue(new RepathTimer().due(5, false, 0));
    }

    @Test
    public void closeRecalculatesEveryFourToElevenTicks() {
        RepathTimer t = new RepathTimer();
        int n = countDue(t, 5, 100);
        assertTrue("con 100 ticks a corta distancia: " + n, n >= 9 && n <= 25);
    }

    @Test
    public void farRecalculatesLessOften() {
        int near = countDue(new RepathTimer(), 5, 200);
        int far = countDue(new RepathTimer(), 40, 200);
        assertTrue("lejos " + far + " < cerca " + near, far < near);
    }

    @Test
    public void dueWhenNavigationFinished() {
        RepathTimer t = new RepathTimer();
        t.due(5, false, 0);
        assertFalse(t.due(5, false, 0));
        assertTrue(t.due(5, true, 0));
    }

    @Test
    public void resetMakesItDueAgain() {
        RepathTimer t = new RepathTimer();
        t.due(5, false, 0);
        t.reset();
        assertTrue(t.due(5, false, 0));
    }

    @Test
    public void randomSpreadsTheDelay() {
        RepathTimer a = new RepathTimer();
        RepathTimer b = new RepathTimer();
        a.due(5, false, 0);
        b.due(5, false, 0.99);
        int ta = 0;
        while (!a.due(5, false, 0)) {
            ta++;
        }
        int tb = 0;
        while (!b.due(5, false, 0.99)) {
            tb++;
        }
        assertEquals(3, ta);
        assertEquals(10, tb);
    }
}
