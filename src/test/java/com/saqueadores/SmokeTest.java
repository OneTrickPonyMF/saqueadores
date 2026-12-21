package com.saqueadores;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class SmokeTest {
    @Test
    public void modIdIsSaqueadores() {
        assertEquals("saqueadores", SaqueadoresMod.MOD_ID);
    }
}
