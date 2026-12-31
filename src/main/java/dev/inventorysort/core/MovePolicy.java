package dev.inventorysort.core;

/**
 * Pure decision table for the Move buttons, mirroring IPN 26.4 defaults:
 * Shift = move all, Ctrl or held cursor stack = focused type, Caps Lock =
 * refill existing stacks, otherwise move matching types. Alt includes the
 * hotbar/off-hand in the player side of the transfer.
 */
public record MovePolicy(MoveMode mode, boolean includeHotbar) {
    public static MovePolicy resolve(boolean shift,
                                     boolean alt,
                                     boolean control,
                                     boolean capsLock,
                                     boolean cursorHeld) {
        if (shift) {
            return new MovePolicy(MoveMode.ALL, alt);
        }
        if (control || cursorHeld) {
            return new MovePolicy(MoveMode.FOCUS, alt);
        }
        if (capsLock) {
            return new MovePolicy(MoveMode.REFILL, alt);
        }
        return new MovePolicy(MoveMode.MATCHING, alt);
    }

    /**
     * IPN adds the hotbar/off-hand to the player side for Caps-Lock refills
     * when moving to the player, even without the Alt modifier.
     */
    public boolean includesHotbarFor(boolean toPlayer) {
        return includeHotbar || (toPlayer && mode == MoveMode.REFILL);
    }
}
