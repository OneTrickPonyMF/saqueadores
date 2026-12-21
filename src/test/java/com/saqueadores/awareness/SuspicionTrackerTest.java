package com.saqueadores.awareness;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.Optional;
import java.util.UUID;
import org.junit.Before;
import org.junit.Test;

public class SuspicionTrackerTest {
    private static final double EPS = 1e-9;
    private SuspicionTracker t;
    private final UUID p = UUID.randomUUID();
    private final SuspicionTracker.Vec v = new SuspicionTracker.Vec(10, 64, 5);

    @Before
    public void setUp() {
        t = new SuspicionTracker(AwarenessSettings.defaults());
    }

    @Test
    public void defaultsMatchSpec() {
        AwarenessSettings s = AwarenessSettings.defaults();
        assertEquals(30, s.suspicionThreshold(), EPS);
        assertEquals(100, s.alertThreshold(), EPS);
        assertEquals(25, s.suspicionTimeoutSeconds(), EPS);
        assertEquals(45, s.searchSeconds(), EPS);
    }

    @Test
    public void startsTranquilo() {
        assertEquals(AwarenessState.TRANQUILO, t.state());
        assertFalse(t.target().isPresent());
    }

    @Test
    public void crossingThirtyGoesSospecha() {
        t.see(p, 40, 1.0, v);
        t.tick(0.0);
        assertEquals(AwarenessState.SOSPECHA, t.state());
        assertEquals(40, t.suspicion(p), EPS);
        assertEquals(Optional.of(v), t.pointOfInterest());
    }

    @Test
    public void reachingHundredGoesAlerta() {
        t.see(p, 60, 2.0, v);
        t.tick(0.0);
        assertEquals(AwarenessState.ALERTA, t.state());
        assertEquals(Optional.of(p), t.target());
        assertEquals(100, t.suspicion(p), EPS);
    }

    @Test
    public void sospechaTimesOutAfter25s() {
        t.see(p, 40, 1.0, v);
        t.tick(0.0);
        for (int i = 0; i < 24; i++) t.tick(1.0);
        assertEquals(AwarenessState.SOSPECHA, t.state());
        for (int i = 0; i < 2; i++) t.tick(1.0);
        assertEquals(AwarenessState.TRANQUILO, t.state());
    }

    @Test
    public void decayDoesNotDropBelowZero() {
        t.see(p, 10, 1.0, v);
        t.tick(0.0);
        for (int i = 0; i < 10; i++) t.tick(1.0);
        assertEquals(0, t.suspicion(p), EPS);
    }

    @Test
    public void alertaWithoutSightSearchesThenFalls() {
        t.see(p, 100, 1.0, v);
        t.tick(0.0);
        assertEquals(AwarenessState.ALERTA, t.state());
        for (int i = 0; i < 44; i++) t.tick(1.0);
        assertEquals(AwarenessState.ALERTA, t.state());
        t.tick(1.0);
        assertEquals(AwarenessState.SOSPECHA, t.state());
        for (int i = 0; i < 25; i++) t.tick(1.0);
        assertEquals(AwarenessState.TRANQUILO, t.state());
    }

    @Test
    public void seeingResetsSearchTimer() {
        t.see(p, 100, 1.0, v);
        t.tick(0.0);
        for (int i = 0; i < 40; i++) t.tick(1.0);
        t.see(p, 5, 0.25, v);
        t.tick(0.0);
        for (int i = 0; i < 44; i++) t.tick(1.0);
        assertEquals(AwarenessState.ALERTA, t.state());
        t.tick(1.0);
        assertNotEquals(AwarenessState.ALERTA, t.state());
    }

    @Test
    public void seenThisTickClearsOnTick() {
        t.see(p, 5, 0.25, v);
        assertTrue(t.seenThisTick(p));
        t.tick(0.25);
        assertFalse(t.seenThisTick(p));
    }

    @Test
    public void hitIsInstantAlerta() {
        t.hit(p, v);
        assertEquals(AwarenessState.ALERTA, t.state());
        assertEquals(Optional.of(p), t.target());
    }

    @Test
    public void allyAlertIsInstantAlerta() {
        t.alertFromAlly(p, v);
        assertEquals(AwarenessState.ALERTA, t.state());
        assertEquals(Optional.of(p), t.target());
    }

    @Test
    public void noiseGivesSospechaNotAlerta() {
        t.hear(v);
        t.tick(0.0);
        assertEquals(AwarenessState.SOSPECHA, t.state());
        assertEquals(Optional.of(v), t.pointOfInterest());
        assertFalse(t.target().isPresent());
        for (int i = 0; i < 26; i++) t.tick(1.0);
        assertEquals(AwarenessState.TRANQUILO, t.state());
    }

    @Test
    public void forgetDropsPlayer() {
        t.hit(p, v);
        t.forget(p);
        assertFalse(t.target().isPresent());
        assertNotEquals(AwarenessState.ALERTA, t.state());
        assertEquals(0, t.suspicion(p), EPS);
    }

    @Test
    public void targetIsHighestAlertedPlayer() {
        UUID q = UUID.randomUUID();
        t.hit(p, v);
        t.see(q, 30, 1.0, v);
        t.tick(0.0);
        assertEquals(Optional.of(p), t.target());
    }
}
