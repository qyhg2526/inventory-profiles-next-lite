package dev.inventorysort.core;

/**
 * A single predicted vanilla click. Button 0 is a left click (pickup).
 * The planner deliberately uses only left clicks.
 */
public record SortClick(int slot, int button) {
    public SortClick {
        if (slot < 0) {
            throw new IllegalArgumentException("slot must not be negative");
        }
        if (button != 0) {
            throw new IllegalArgumentException("only left clicks are generated");
        }
    }
}
