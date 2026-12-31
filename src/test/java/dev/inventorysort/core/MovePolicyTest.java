package dev.inventorysort.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pins the IPN-compatible modifier precedence used by the two Move buttons. */
final class MovePolicyTest {
    @Test
    void defaultIsMoveMatchingWithoutHotbar() {
        MovePolicy policy = MovePolicy.resolve(false, false, false, false, false);
        assertEquals(MoveMode.MATCHING, policy.mode());
        assertFalse(policy.includeHotbar());
    }

    @Test
    void shiftWinsOverFocusRefillAndAltOnlyAffectsHotbar() {
        MovePolicy policy = MovePolicy.resolve(true, true, true, true, true);
        assertEquals(MoveMode.ALL, policy.mode());
        assertTrue(policy.includeHotbar());
    }

    @Test
    void controlAndHeldCursorFocusTheTypeBeforeCapsLock() {
        assertEquals(MoveMode.FOCUS, MovePolicy.resolve(false, false, true, true, false).mode());
        assertEquals(MoveMode.FOCUS, MovePolicy.resolve(false, false, false, false, true).mode());
    }

    @Test
    void capsLockRefillsAndIncludesHotbarOnlyTowardPlayer() {
        MovePolicy policy = MovePolicy.resolve(false, false, false, true, false);
        assertEquals(MoveMode.REFILL, policy.mode());
        assertFalse(policy.includesHotbarFor(false));
        assertTrue(policy.includesHotbarFor(true));
        assertTrue(MovePolicy.resolve(false, true, false, false, false).includesHotbarFor(false));
    }
}
