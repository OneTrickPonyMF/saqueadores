package com.saqueadores.awareness;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VisionMathTest {
    private static final double EPS = 1e-9;
    private final VisionSettings s = VisionSettings.defaults();

    private double g(double angle, double dist, int light, boolean crouch, boolean sprint, boolean cover) {
        return VisionMath.gainPerSecond(s, angle, dist, light, crouch, sprint, cover);
    }

    @Test
    public void defaultsMatchSpec() {
        assertEquals(110, s.coneDegrees(), EPS);
        assertEquals(48, s.dayRange(), EPS);
        assertEquals(12, s.darkRange(), EPS);
        assertEquals(0.5, s.crouchFactor(), EPS);
        assertEquals(2.0, s.sprintFactor(), EPS);
    }

    @Test
    public void behindIsZero() {
        assertEquals(0, g(90, 5, 15, false, false, false), EPS);
        assertEquals(0, g(56, 5, 15, false, false, false), EPS);
        assertTrue(g(54, 5, 15, false, false, false) > 0);
    }

    @Test
    public void rangeAtLight15Is48AndAt0Is12() {
        assertEquals(48, VisionMath.effectiveRange(s, 15), EPS);
        assertEquals(12, VisionMath.effectiveRange(s, 0), EPS);
        assertEquals(30, VisionMath.effectiveRange(s, 7.5), 1e-6);
    }

    @Test
    public void beyondRangeIsZero() {
        assertEquals(0, g(0, 50, 15, false, false, false), EPS);
        assertEquals(0, g(0, 13, 0, false, false, false), EPS);
        assertTrue(g(0, 11, 0, false, false, false) > 0);
    }

    @Test
    public void closerIsFaster() {
        assertTrue(g(0, 5, 15, false, false, false) > g(0, 30, 15, false, false, false));
    }

    @Test
    public void centredIsFaster() {
        assertTrue(g(0, 10, 15, false, false, false) > g(50, 10, 15, false, false, false));
    }

    @Test
    public void crouchHalves() {
        assertEquals(0.5, g(10, 10, 15, true, false, false) / g(10, 10, 15, false, false, false), 1e-9);
    }

    @Test
    public void sprintDoubles() {
        assertEquals(2.0, g(10, 10, 15, false, true, false) / g(10, 10, 15, false, false, false), 1e-9);
    }

    @Test
    public void coverHalves() {
        assertEquals(0.5, g(10, 10, 15, false, false, true) / g(10, 10, 15, false, false, false), 1e-9);
    }

    @Test
    public void tenBlocksDaylightCentredReachesAlertaQuickly() {
        assertTrue(g(0, 10, 15, false, false, false) >= 40);
    }

    @Test
    public void crouchingInDarkFarAwayIsSlow() {
        // agachado, de noche, a 10 bloques y de costado: tarda más de 10 s en llegar a 100
        assertTrue(g(40, 10, 2, true, false, false) < 10);
    }
}
