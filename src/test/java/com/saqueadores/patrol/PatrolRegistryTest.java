package com.saqueadores.patrol;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.UUID;
import org.junit.Test;

public class PatrolRegistryTest {
    private final PatrolRegistry r = new PatrolRegistry();
    private final UUID a = UUID.randomUUID();

    @Test
    public void registerAndCount() {
        r.register(a, 3, 100);
        r.register(UUID.randomUUID(), 2, 100);
        assertEquals(2, r.count());
        assertTrue(r.contains(a));
        assertEquals(3, r.alive(a));
    }

    @Test
    public void expiresAfterNoContact() {
        r.register(a, 3, 100);
        assertFalse(r.isExpired(a, 100 + 12000, 12000));
        assertTrue(r.isExpired(a, 100 + 12001, 12000));
        r.touch(a, 5000);
        assertFalse(r.isExpired(a, 100 + 12001, 12000));
    }

    @Test
    public void unknownIsExpired() {
        assertTrue(r.isExpired(UUID.randomUUID(), 0, 12000));
    }

    @Test
    public void removedWhenLastMemberDies() {
        r.register(a, 2, 0);
        r.memberDied(a);
        assertTrue(r.contains(a));
        r.memberDied(a);
        assertFalse(r.contains(a));
        r.memberDied(a);
        assertEquals(0, r.count());
    }

    @Test
    public void pruneDropsOldPatrols() {
        r.register(a, 2, 0);
        UUID b = UUID.randomUUID();
        r.register(b, 2, 20000);
        assertEquals(1, r.pruneExpired(24000, 12000));
        assertFalse(r.contains(a));
        assertTrue(r.contains(b));
    }

    @Test
    public void contactInTheFutureCountsAsNow() {
        r.register(a, 3, 50000);
        assertFalse(r.isExpired(a, 1000, 12000));
        assertFalse(r.isExpired(a, 1000 + 12000, 12000));
        assertTrue("ya no queda colgada para siempre", r.isExpired(a, 1000 + 12001, 12000));
    }
}
