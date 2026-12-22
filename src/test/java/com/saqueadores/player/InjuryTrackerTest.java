package com.saqueadores.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class InjuryTrackerTest {
    private final InjuryTracker t = new InjuryTracker(0.30);

    private static InjuryTracker.Snapshot fa(double fraction, int broken, int healers, boolean morphine) {
        return new InjuryTracker.Snapshot(fraction, broken, healers, morphine, true, true);
    }

    private static InjuryTracker.Snapshot vanilla(double fraction) {
        return new InjuryTracker.Snapshot(fraction, 0, 0, false, true, false);
    }

    @Test
    public void firstLookIsSilent() {
        assertNull(t.update(fa(0.1, 2, 0, false), 0.5, 0));
    }

    @Test
    public void brokenPartScreams() {
        t.update(fa(1, 0, 0, false), 0.5, 0);
        assertEquals(PlayerSound.PARTE_ROTA, t.update(fa(0.8, 1, 0, false), 0.5, 0));
        assertNull("la misma parte rota no vuelve a gritar", t.update(fa(0.8, 1, 0, false), 0.5, 0));
        assertEquals(PlayerSound.PARTE_ROTA, t.update(fa(0.7, 2, 0, false), 0.5, 0));
    }

    @Test
    public void lowHealthIsAStateNotASound() {
        t.update(fa(1, 0, 0, false), 0.5, 0);
        assertFalse(t.isLow());
        assertNull(t.update(fa(0.2, 0, 0, false), 0.5, 0));
        assertTrue(t.isLow());
        for (int i = 0; i < 100; i++) {
            assertNull("poca vida ya no es un sonido suelto", t.update(fa(0.2, 0, 0, false), 0.5, 0));
        }
        t.update(fa(0.5, 0, 0, false), 0.5, 0);
        assertFalse(t.isLow());
    }

    @Test
    public void bandageSilencesLowWhileHealing() {
        t.update(fa(0.2, 0, 0, false), 0.5, 0);
        assertTrue(t.isLow());
        assertEquals(PlayerSound.CURADO, t.update(fa(0.2, 0, 1, false), 0.5, 0));
        assertFalse("al sonar el alivio se corta el quejido", t.isLow());
        for (int i = 0; i < 60; i++) {
            t.update(fa(0.22, 0, 1, false), 0.5, 0);
            assertFalse("mientras la venda cura, no vuelve", t.isLow());
        }
        // terminó de curar y sigue con poca vida: después de la pausa, vuelve
        for (int i = 0; i < 20; i++) {
            t.update(fa(0.25, 0, 0, false), 0.5, 0);
        }
        assertTrue(t.isLow());
    }

    @Test
    public void morphineSilencesLowWhileActive() {
        t.update(fa(0.2, 0, 0, false), 0.5, 0);
        assertEquals(PlayerSound.CURADO, t.update(fa(0.2, 0, 0, true), 0.5, 0));
        assertFalse(t.isLow());
        for (int i = 0; i < 40; i++) {
            t.update(fa(0.2, 0, 0, true), 0.5, 0);
            assertFalse(t.isLow());
        }
    }

    @Test
    public void vanillaHealCutsLowForAWhile() {
        t.update(vanilla(0.05), 0.5, 0);
        assertTrue(t.isLow());
        assertEquals(PlayerSound.CURADO, t.update(vanilla(0.27), 0.5, 0));
        assertFalse(t.isLow());
        for (int i = 0; i < 19; i++) {
            t.update(vanilla(0.27), 0.5, 0);
            assertFalse("paso " + i, t.isLow());
        }
        t.update(vanilla(0.27), 0.5, 0);
        assertTrue("a los 10 s vuelve si sigue con poca vida", t.isLow());
    }

    @Test
    public void deadIsNotLow() {
        t.update(fa(0.2, 0, 0, false), 0.5, 0);
        t.update(new InjuryTracker.Snapshot(0, 3, 0, false, false, true), 0.5, 0);
        assertFalse(t.isLow());
    }

    @Test
    public void bandageOrMorphineSoundsHealed() {
        t.update(fa(0.5, 1, 0, false), 0.5, 0);
        assertEquals(PlayerSound.CURADO, t.update(fa(0.5, 1, 1, false), 0.5, 0));
        assertNull("sigue la misma venda", t.update(fa(0.6, 1, 1, false), 0.5, 0));
        assertEquals(PlayerSound.CURADO, t.update(fa(0.6, 1, 1, true), 0.5, 0));
    }

    @Test
    public void vanillaHealedOnBigJump() {
        t.update(vanilla(0.2), 0.5, 0);
        assertNull("regenerar de a poco no cuenta", t.update(vanilla(0.25), 0.5, 0));
        assertEquals(PlayerSound.CURADO, t.update(vanilla(0.6), 0.5, 0));
    }

    @Test
    public void brokenWinsOverOthersAndOnlyOneSoundAtATime() {
        t.update(fa(0.5, 0, 0, false), 0.5, 0);
        assertEquals(PlayerSound.PARTE_ROTA, t.update(fa(0.1, 1, 1, false), 0.5, 0));
    }

    @Test
    public void deadResets() {
        t.update(fa(1, 0, 0, false), 0.5, 0);
        assertNull(t.update(new InjuryTracker.Snapshot(0, 3, 0, false, false, true), 0.5, 0));
        assertNull("al revivir no grita por lo de antes", t.update(fa(1, 0, 0, false), 0.5, 0));
    }

    @Test
    public void soundIds() {
        assertEquals("jugador_parte_rota", PlayerSound.PARTE_ROTA.id());
        assertEquals("jugador_poca_vida", PlayerSound.POCA_VIDA.id());
        assertEquals("jugador_curado", PlayerSound.CURADO.id());
    }
}
