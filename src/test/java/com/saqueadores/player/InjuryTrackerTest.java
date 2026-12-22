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
    public void bandageWhileLowIsSilentAndKeepsGroaning() {
        t.update(fa(0.2, 0, 0, false), 0.5, 0);
        assertNull("poner la venda no suena", t.update(fa(0.2, 0, 1, false), 0.5, 0));
        assertTrue(t.isLow());
    }

    @Test
    public void reliefWhenGoingAboveLow() {
        t.update(fa(0.2, 0, 1, false), 0.5, 0);
        assertNull(t.update(fa(0.29, 0, 1, false), 0.5, 0));
        assertEquals(PlayerSound.CURADO, t.update(fa(0.31, 0, 1, false), 0.5, 0));
        assertFalse(t.isLow());
        assertNull("una sola vez", t.update(fa(0.35, 0, 1, false), 0.5, 0));
    }

    @Test
    public void reliefWithMorphineWhileLow() {
        t.update(fa(0.2, 0, 0, false), 0.5, 0);
        assertEquals(PlayerSound.CURADO, t.update(fa(0.2, 0, 0, true), 0.5, 0));
        assertFalse(t.isLow());
        for (int i = 0; i < 40; i++) {
            assertNull(t.update(fa(0.2, 0, 0, true), 0.5, 0));
            assertFalse(t.isLow());
        }
        assertNull("se pasó la morfina: vuelve el quejido, sin sonido suelto", t.update(fa(0.2, 0, 0, false), 0.5, 0));
        assertTrue(t.isLow());
    }

    @Test
    public void noReliefIfNeverLow() {
        t.update(fa(0.6, 0, 0, false), 0.5, 0);
        assertNull(t.update(fa(0.6, 0, 1, false), 0.5, 0));
        assertNull(t.update(fa(0.7, 0, 1, true), 0.5, 0));
        t.update(vanilla(0.5), 0.5, 0);
        assertNull(t.update(vanilla(0.9), 0.5, 0));
    }

    @Test
    public void vanillaReliefWhenGoingAboveLow() {
        t.update(vanilla(0.05), 0.5, 0);
        assertNull(t.update(vanilla(0.27), 0.5, 0));
        assertEquals(PlayerSound.CURADO, t.update(vanilla(0.5), 0.5, 0));
    }

    @Test
    public void dyingIsNotRelief() {
        t.update(fa(0.2, 0, 0, false), 0.5, 0);
        assertNull(t.update(new InjuryTracker.Snapshot(0, 3, 0, false, false, true), 0.5, 0));
    }

    @Test
    public void deadIsNotLow() {
        t.update(fa(0.2, 0, 0, false), 0.5, 0);
        t.update(new InjuryTracker.Snapshot(0, 3, 0, false, false, true), 0.5, 0);
        assertFalse(t.isLow());
    }

    @Test
    public void brokenWinsOverOthersAndOnlyOneSoundAtATime() {
        t.update(fa(0.5, 0, 0, false), 0.5, 0);
        assertEquals(PlayerSound.PARTE_ROTA, t.update(fa(0.1, 1, 1, false), 0.5, 0));
        t.update(fa(0.1, 1, 1, false), 0.5, 0);
        assertEquals("salir de poca vida rompiendo una parte: gana el grito", PlayerSound.PARTE_ROTA,
                t.update(fa(0.5, 2, 1, false), 0.5, 0));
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
