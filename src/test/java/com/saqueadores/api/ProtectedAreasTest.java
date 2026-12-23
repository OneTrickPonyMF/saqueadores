package com.saqueadores.api;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ProtectedAreasTest {
    @Test
    public void registeredAreaProtects() {
        ProtectedAreas.register("prueba", (lvl, x, y, z) -> x * x + z * z <= 100);
        assertTrue(ProtectedAreas.isProtected(null, 3, 64, 4));
        assertFalse(ProtectedAreas.isProtected(null, 30, 64, 0));
        ProtectedAreas.unregister("prueba");
        assertFalse(ProtectedAreas.isProtected(null, 3, 64, 4));
    }

    @Test
    public void noAreasProtectNothing() {
        assertFalse(ProtectedAreas.isProtected(null, 0, 0, 0));
    }
}
