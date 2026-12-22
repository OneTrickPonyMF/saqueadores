package com.saqueadores.camp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CampRulesTest {
    private static final long DAY = 24000;

    @Test
    public void repopulatesAfterFourteenDaysWhenNobodyAround() {
        assertFalse(CampRules.shouldRepopulate(1000, 1000 + 14 * DAY - 1, 14, false, false, false));
        assertTrue(CampRules.shouldRepopulate(1000, 1000 + 14 * DAY, 14, false, false, false));
    }

    @Test
    public void notWhilePopulated() {
        assertFalse(CampRules.shouldRepopulate(-1, 100 * DAY, 14, false, false, false));
    }

    @Test
    public void blockedByPlayerBedOrClaim() {
        long t = 20 * DAY;
        assertFalse(CampRules.shouldRepopulate(0, t, 14, true, false, false));
        assertFalse(CampRules.shouldRepopulate(0, t, 14, false, true, false));
        assertFalse(CampRules.shouldRepopulate(0, t, 14, false, false, true));
    }

    @Test
    public void halfGuardsAtLeastOneSitter() {
        assertEquals(CampRole.GUARDIA, CampRules.roleFor(0, 3));
        assertEquals(CampRole.GUARDIA, CampRules.roleFor(1, 3));
        assertEquals(CampRole.SENTADO, CampRules.roleFor(2, 3));
        assertEquals(CampRole.SENTADO, CampRules.roleFor(3, 6));
        assertEquals(CampRole.GUARDIA, CampRules.roleFor(0, 1));
        assertEquals(CampRole.SENTADO, CampRules.roleFor(1, 2));
    }

    @Test
    public void seatsAroundTheFire() {
        for (int i = 0; i < 4; i++) {
            double[] s = CampRules.seatOffset(i, 4, 2.5);
            assertEquals(2.5, Math.hypot(s[0], s[1]), 1e-9);
        }
        double[] a = CampRules.seatOffset(0, 2, 2.5);
        double[] b = CampRules.seatOffset(1, 2, 2.5);
        assertEquals("dos asientos quedan enfrentados", -a[0], b[0], 1e-9);
    }
}
