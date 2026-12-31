package dev.inventorysort.core;

/** The four operations reachable from an IPN Move button. */
public enum MoveMode {
    /** Default: move only item types that already exist on the destination side. */
    MATCHING,
    /** Shift held: move every eligible source stack. */
    ALL,
    /** Ctrl held or a stack is on the cursor: move only the focused item type. */
    FOCUS,
    /** Caps Lock held: only top up existing non-full destination stacks. */
    REFILL
}
