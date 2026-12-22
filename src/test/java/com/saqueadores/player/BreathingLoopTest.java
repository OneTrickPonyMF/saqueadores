package com.saqueadores.player;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BreathingLoopTest {
    private final BreathingLoop loop = new BreathingLoop(40);

    /** Avanza {@code ticks} ticks sin que suene nada; dice si en alguno pidió arrancar. */
    private boolean silentTicks(int ticks) {
        boolean started = false;
        for (int i = 0; i < ticks; i++) {
            started |= loop.tick(false, 200, 300, 0);
        }
        return started;
    }

    @Test
    public void nothingWhileNotLow() {
        assertFalse(silentTicks(500));
    }

    @Test
    public void firstClipAfterTwoSeconds() {
        loop.setLow(true);
        assertFalse(silentTicks(40));
        assertTrue(loop.tick(false, 200, 300, 0));
    }

    @Test
    public void neverStartsWhileOneIsPlaying() {
        loop.setLow(true);
        silentTicks(40);
        assertTrue(loop.tick(false, 200, 300, 0));
        // un audio largo: 56 s sonando
        for (int i = 0; i < 56 * 20; i++) {
            assertFalse("tick " + i, loop.tick(true, 200, 300, 0));
        }
        // terminó: pausa de 200 ticks antes del siguiente
        assertFalse(silentTicks(200));
        assertTrue(loop.tick(false, 200, 300, 0));
    }

    @Test
    public void notLowStopsAndRestartsWithDelay() {
        loop.setLow(true);
        silentTicks(40);
        assertTrue(loop.tick(false, 200, 300, 0));
        loop.setLow(false);
        assertFalse(loop.tick(false, 200, 300, 0));
        loop.setLow(true);
        assertFalse(silentTicks(40));
        assertTrue(loop.tick(false, 200, 300, 0));
    }

    @Test
    public void missingAudioRetriesOnlyAfterPause() {
        loop.setLow(true);
        silentTicks(40);
        assertTrue(loop.tick(false, 200, 300, 0));
        // no llegó a sonar (carpeta vacía): espera la pausa entera antes de volver a intentar
        assertFalse(silentTicks(200));
        assertTrue(loop.tick(false, 200, 300, 0));
    }

    @Test
    public void interruptCutsAndWaitsFullPause() {
        loop.setLow(true);
        silentTicks(40);
        assertTrue(loop.tick(false, 200, 300, 0));
        for (int i = 0; i < 100; i++) {
            loop.tick(true, 200, 300, 0);
        }
        // suena el alivio: se corta el audio y espera la pausa entera antes del siguiente
        loop.interrupt();
        assertFalse(silentTicks(200));
        assertTrue(loop.tick(false, 200, 300, 0));
    }

    @Test
    public void interruptWhileNotLowDoesNothing() {
        loop.interrupt();
        assertFalse(silentTicks(300));
    }
}
