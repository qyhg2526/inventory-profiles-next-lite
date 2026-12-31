package dev.inventorysort.core;

import java.util.List;

/**
 * An ordered set of physical key codes. IPN encodes a comma-separated list
 * such as "R,T" as one chord, not as alternative bindings.
 */
public final class KeyChord {
    private static final KeyChord EMPTY = new KeyChord(List.of());

    private final List<Integer> keys;

    private KeyChord(List<Integer> keys) {
        this.keys = List.copyOf(keys);
    }

    public static KeyChord of(int... keys) {
        if (keys.length == 0) {
            return EMPTY;
        }
        Integer[] boxed = new Integer[keys.length];
        for (int i = 0; i < keys.length; i++) {
            boxed[i] = keys[i];
        }
        return new KeyChord(List.of(boxed));
    }

    public static KeyChord ofList(List<Integer> keys) {
        return keys.isEmpty() ? EMPTY : new KeyChord(keys);
    }

    public static KeyChord empty() {
        return EMPTY;
    }

    public List<Integer> keys() {
        return keys;
    }

    public boolean isEmpty() {
        return keys.isEmpty();
    }

    /** IPN's GUI_DEFAULT: the currently held keys must equal the binding exactly. */
    public boolean matchesExact(List<Integer> pressedKeys) {
        return !keys.isEmpty() && pressedKeys.equals(keys);
    }

    /**
     * IPN's GUI_EXTRA with orderSensitive=true and activateOn=PRESS: the
     * latest pressed key is the last binding key and the pressed sequence
     * ends with the full binding. Extra keys before or after are permitted
     * (for example Shift,R,T for Move All).
     */
    public boolean matchesSuffix(List<Integer> pressedKeys) {
        if (keys.isEmpty() || pressedKeys.size() < keys.size()) {
            return false;
        }
        return pressedKeys.subList(pressedKeys.size() - keys.size(), pressedKeys.size()).equals(keys);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof KeyChord chord && keys.equals(chord.keys);
    }

    @Override
    public int hashCode() {
        return keys.hashCode();
    }

    @Override
    public String toString() {
        return "KeyChord" + keys;
    }
}
