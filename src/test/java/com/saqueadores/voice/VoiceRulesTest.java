package com.saqueadores.voice;

import static com.saqueadores.awareness.AwarenessState.ALERTA;
import static com.saqueadores.awareness.AwarenessState.SOSPECHA;
import static com.saqueadores.awareness.AwarenessState.TRANQUILO;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Optional;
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
