package com.saqueadores.awareness;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.UUID;
import org.junit.Test;

public class IndicatorTrackerTest {
    private static final UUID P = UUID.randomUUID();
    private static final double ALERT = 100;
    private static final double DT = 0.25;

    private final IndicatorTracker t = new IndicatorTracker(3.0);

    private Indicator own(AwarenessState s, double suspicion) {
        return t.update(P, s, suspicion, ALERT, s, DT);
    }

    @Test
    public void tranquiloShowsNothing() {
        assertEquals(Indicator.NONE, own(AwarenessState.TRANQUILO, 20));
    }

    @Test
    public void sospechaShowsQuestionFilledBySuspicion() {
        Indicator i = own(AwarenessState.SOSPECHA, 50);
        assertEquals(Indicator.Kind.SOSPECHA, i.kind());
        assertEquals(0.5f, i.fill(), 1e-6);
    }

    @Test
    public void fillIsClamped() {
        assertEquals(1f, own(AwarenessState.SOSPECHA, 250).fill(), 1e-6);
        assertEquals(0f, own(AwarenessState.SOSPECHA, -5).fill(), 1e-6);
    }

    @Test
    public void alertShowsExclamationForThreeSecondsThenNothing() {
        own(AwarenessState.SOSPECHA, 90);
        assertEquals(Indicator.Kind.ALERTA, own(AwarenessState.ALERTA, 100).kind());
        // 3 s = 12 pasos de 0,25 s: el primero ya mostró el "!", quedan 11 con "!" y después nada.
        for (int i = 0; i < 11; i++) {
            assertEquals("paso " + i, Indicator.Kind.ALERTA, own(AwarenessState.ALERTA, 100).kind());
        }
        assertEquals(Indicator.NONE, own(AwarenessState.ALERTA, 100));
        assertEquals(Indicator.NONE, own(AwarenessState.ALERTA, 100));
    }

    @Test
    public void straightFromTranquiloToAlertaAlsoShowsExclamation() {
        own(AwarenessState.TRANQUILO, 0);
        assertEquals(Indicator.Kind.ALERTA, own(AwarenessState.ALERTA, 100).kind());
    }

    @Test
    public void alertAgainAfterSearchShowsExclamationAgain() {
        own(AwarenessState.ALERTA, 100);
        for (int i = 0; i < 20; i++) {
            own(AwarenessState.ALERTA, 100);
        }
        assertEquals(Indicator.Kind.SOSPECHA, own(AwarenessState.SOSPECHA, 31).kind());
        assertEquals(Indicator.Kind.ALERTA, own(AwarenessState.ALERTA, 100).kind());
    }

    @Test
    public void suspiciousOfSomethingElseShowsEmptyQuestion() {
        Indicator i = t.update(P, AwarenessState.TRANQUILO, 10, ALERT, AwarenessState.SOSPECHA, DT);
        assertEquals(Indicator.Kind.SOSPECHA, i.kind());
        assertEquals(0f, i.fill(), 1e-6);
    }

    @Test
    public void inCombatWithSomeoneElseShowsNothing() {
        assertEquals(Indicator.NONE, t.update(P, AwarenessState.TRANQUILO, 10, ALERT, AwarenessState.ALERTA, DT));
    }

    @Test
    public void forgetStartsOver() {
        own(AwarenessState.ALERTA, 100);
        for (int i = 0; i < 20; i++) {
            own(AwarenessState.ALERTA, 100);
        }
        t.forget(P);
        assertEquals(Indicator.Kind.ALERTA, own(AwarenessState.ALERTA, 100).kind());
    }

    @Test
    public void retainOnlyForgetsOthers() {
        own(AwarenessState.ALERTA, 100);
        for (int i = 0; i < 20; i++) {
            own(AwarenessState.ALERTA, 100);
        }
        t.retainOnly(java.util.Set.of(UUID.randomUUID()));
        assertEquals(Indicator.Kind.ALERTA, own(AwarenessState.ALERTA, 100).kind());
    }

    @Test
    public void sendRules() {
        Indicator q = new Indicator(Indicator.Kind.SOSPECHA, 0.5f);
        assertFalse("nada nuevo que mandar", IndicatorTracker.needsSend(null, Indicator.NONE, 0));
        assertTrue(IndicatorTracker.needsSend(null, q, 0));
        assertFalse(IndicatorTracker.needsSend(q, new Indicator(Indicator.Kind.SOSPECHA, 0.52f), 5));
        assertTrue(IndicatorTracker.needsSend(q, new Indicator(Indicator.Kind.SOSPECHA, 0.56f), 5));
        assertTrue(IndicatorTracker.needsSend(q, Indicator.NONE, 5));
        assertTrue("se repite cada 2 s por si el cliente lo perdió", IndicatorTracker.needsSend(q, q, 40));
        assertFalse(IndicatorTracker.needsSend(Indicator.NONE, Indicator.NONE, 400));
    }
}
