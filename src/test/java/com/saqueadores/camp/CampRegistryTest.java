package com.saqueadores.camp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class CampRegistryTest {
    private final CampRegistry r = new CampRegistry();

    @Test
    public void populateAndEmpty() {
        CampRegistry.Camp c = r.getOrCreate("ow|1", "casa_barricada");
        assertFalse(c.initialized);
        r.populated("ow|1", 4, List.of(10L, 20L));
        assertTrue(c.initialized);
        assertEquals(4, c.alive);
        assertEquals(-1, c.emptySince);
        r.memberDied("ow|1", 500);
        r.memberDied("ow|1", 600);
        r.memberDied("ow|1", 700);
        assertEquals(-1, c.emptySince);
        r.memberDied("ow|1", 800);
        assertEquals(0, c.alive);
        assertEquals("vacío desde que murió el último", 800, c.emptySince);
        r.memberDied("ow|1", 900);
        assertEquals(0, c.alive);
        assertEquals(800, c.emptySince);
    }

    @Test
    public void repopulateKeepsChestsAndResets() {
        r.getOrCreate("ow|2", "control_ruta");
        r.populated("ow|2", 3, List.of(5L));
        for (int i = 0; i < 3; i++) {
            r.memberDied("ow|2", 100);
        }
        r.repopulated("ow|2", 5);
        CampRegistry.Camp c = r.get("ow|2");
        assertEquals(5, c.alive);
        assertEquals(-1, c.emptySince);
        assertEquals(List.of(5L), c.chests);
    }

    @Test
    public void markEmptyWhenMembersVanished() {
        r.getOrCreate("ow|3", "estacion_servicio");
        r.populated("ow|3", 3, List.of());
        r.markEmpty("ow|3", 1234);
        assertEquals(0, r.get("ow|3").alive);
        assertEquals(1234, r.get("ow|3").emptySince);
    }

    @Test
    public void unknownCampIsIgnored() {
        r.memberDied("nada", 1);
        assertEquals(0, r.count());
    }
}
