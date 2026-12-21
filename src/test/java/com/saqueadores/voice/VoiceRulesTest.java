package com.saqueadores.voice;

import static com.saqueadores.awareness.AwarenessState.ALERTA;
import static com.saqueadores.awareness.AwarenessState.SOSPECHA;
import static com.saqueadores.awareness.AwarenessState.TRANQUILO;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.Optional;
import java.util.Random;
import org.junit.Test;

public class VoiceRulesTest {
    @Test
    public void transitions() {
        assertEquals(Optional.of(Situation.SOSPECHA), VoiceRules.onStateChange(TRANQUILO, SOSPECHA));
        assertEquals(Optional.of(Situation.CONTACTO), VoiceRules.onStateChange(TRANQUILO, ALERTA));
        assertEquals(Optional.of(Situation.CONTACTO), VoiceRules.onStateChange(SOSPECHA, ALERTA));
        assertEquals(Optional.of(Situation.FALSA_ALARMA), VoiceRules.onStateChange(SOSPECHA, TRANQUILO));
        assertEquals(Optional.empty(), VoiceRules.onStateChange(ALERTA, SOSPECHA));
        assertEquals(Optional.empty(), VoiceRules.onStateChange(ALERTA, ALERTA));
        assertEquals(Optional.empty(), VoiceRules.onStateChange(TRANQUILO, TRANQUILO));
    }

    @Test
    public void pickNeverRepeatsWithSeveral() {
        Random r = new Random(1);
        int last = -1;
        for (int i = 0; i < 1000; i++) {
            int next = VoiceRules.pickIndex(3, last, r::nextInt);
            assertTrue(next >= 0 && next < 3);
            assertNotEquals(last, next);
            last = next;
        }
    }

    @Test
    public void firstPickCanBeAnyFile() {
        assertEquals(2, VoiceRules.pickIndex(3, -1, n -> n - 1));
    }

    @Test
    public void pickSingleAndEmpty() {
        assertEquals(0, VoiceRules.pickIndex(1, 0, n -> 0));
        assertEquals(-1, VoiceRules.pickIndex(0, -1, n -> 0));
    }

    @Test
    public void cooldown() {
        assertTrue(VoiceRules.ready(100, 40, 60));
        assertFalse(VoiceRules.ready(99, 40, 60));
        assertTrue(VoiceRules.ready(0, Long.MIN_VALUE / 2, 60));
    }

    @Test
    public void situationIdsMatchFolders() {
        assertEquals("falsa_alarma", Situation.FALSA_ALARMA.id());
        assertEquals("companero_caido", Situation.COMPANERO_CAIDO.id());
        assertEquals(11, Situation.values().length);
    }
}
