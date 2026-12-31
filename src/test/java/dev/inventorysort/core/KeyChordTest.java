package dev.inventorysort.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** IPN chord rules: exact for GUI_DEFAULT, latest-key suffix for GUI_EXTRA. */
final class KeyChordTest {
    private static final int R = 82;
    private static final int T = 84;
    private static final int SHIFT = 340;

    @Test
    void unboundNeverMatches() {
        KeyChord unbound = KeyChord.empty();
        assertTrue(unbound.isEmpty());
        assertFalse(unbound.matchesExact(List.of()));
        assertFalse(unbound.matchesExact(List.of(R)));
        assertFalse(unbound.matchesSuffix(List.of(R)));
    }

    @Test
    void guiDefaultRequiresExactKeysInOrder() {
        KeyChord sort = KeyChord.of(R);
        assertTrue(sort.matchesExact(List.of(R)));
        assertFalse(sort.matchesExact(List.of(SHIFT, R)));
        assertFalse(sort.matchesExact(List.of(R, T)));
        assertFalse(sort.matchesExact(List.of()));
    }

    @Test
    void guiExtraMatchesSuffixSoShiftMoveAllWorks() {
        KeyChord move = KeyChord.of(R, T);
        assertTrue(move.matchesSuffix(List.of(R, T)));
        assertTrue(move.matchesSuffix(List.of(SHIFT, R, T)));
        assertFalse(move.matchesSuffix(List.of(T, R)));
        assertFalse(move.matchesSuffix(List.of(R)));
        assertFalse(move.matchesSuffix(List.of(SHIFT, T)));
    }

    @Test
    void openConfigChordIsOrderSensitive() {
        KeyChord open = KeyChord.of(R, 67);
        assertTrue(open.matchesExact(List.of(R, 67)));
        assertFalse(open.matchesExact(List.of(67, R)));
        assertFalse(open.matchesExact(List.of(R, 67, SHIFT)));
    }
}
