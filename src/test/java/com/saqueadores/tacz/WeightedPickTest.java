package com.saqueadores.tacz;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class WeightedPickTest {
    @Test
    public void picksByWeight() {
        int[] w = {40, 20, 25, 5, 10};
        assertEquals(100, WeightedPick.total(w));
        assertEquals(0, WeightedPick.pick(w, 0));
        assertEquals(0, WeightedPick.pick(w, 39));
        assertEquals(1, WeightedPick.pick(w, 40));
        assertEquals(2, WeightedPick.pick(w, 60));
        assertEquals(3, WeightedPick.pick(w, 85));
        assertEquals(4, WeightedPick.pick(w, 99));
    }

    @Test
    public void zeroWeightNeverPicked() {
        int[] w = {0, 10, 0};
        for (int roll = 0; roll < 10; roll++) {
            assertEquals(1, WeightedPick.pick(w, roll));
        }
    }

    @Test
    public void allZeroOrNegativeGivesMinusOne() {
        assertEquals(0, WeightedPick.total(new int[] {0, -3}));
        assertEquals(-1, WeightedPick.pick(new int[] {0, -3}, 0));
    }
}
