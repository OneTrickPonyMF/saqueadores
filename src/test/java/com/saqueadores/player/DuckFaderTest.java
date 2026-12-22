package com.saqueadores.player;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class DuckFaderTest {
    @Test
    public void fadesDownInOneSecondAndBack() {
        DuckFader f = new DuckFader(20);
        assertEquals(1f, f.factor(), 1e-6);
        for (int i = 0; i < 10; i++) {
            f.tick(true, 0.3f);
        }
        assertEquals(0.65f, f.factor(), 1e-4);
        for (int i = 0; i < 10; i++) {
            f.tick(true, 0.3f);
        }
        assertEquals(0.3f, f.factor(), 1e-4);
        f.tick(true, 0.3f);
        assertEquals("se queda abajo", 0.3f, f.factor(), 1e-4);
        for (int i = 0; i < 20; i++) {
            f.tick(false, 0.3f);
        }
        assertEquals(1f, f.factor(), 1e-4);
    }

    @Test
    public void changingReportsOnlyWhileMoving() {
        DuckFader f = new DuckFader(20);
        assertEquals(false, f.tick(false, 0.3f));
        assertEquals(true, f.tick(true, 0.3f));
        for (int i = 0; i < 19; i++) {
            f.tick(true, 0.3f);
        }
        assertEquals(false, f.tick(true, 0.3f));
    }

    @Test
    public void levelIsClamped() {
        DuckFader f = new DuckFader(1);
        f.tick(true, -2f);
        assertEquals(0.05f, f.factor(), 1e-6);
        f.tick(true, 5f);
        assertEquals(1f, f.factor(), 1e-6);
    }
}
