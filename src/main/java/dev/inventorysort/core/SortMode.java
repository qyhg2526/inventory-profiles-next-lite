package dev.inventorysort.core;

import java.util.Locale;

/**
 * The built-in ordering rules that can be selected with the mouse wheel on
 * the regular sort button.
 */
public enum SortMode {
    DEFAULT("default"),
    ITEM_NAME("item_name"),
    ITEM_ID("item_id"),
    RAW_ID("raw_id"),
    ACCUMULATED_COUNT_DESCENDING("accumulated_count_descending"),
    ACCUMULATED_COUNT_ASCENDING("accumulated_count_ascending");

    private final String id;

    SortMode(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public String translationKey() {
        return "inventorysort.sort_mode." + id;
    }

    public SortMode next(int amount) {
        SortMode[] values = values();
        return values[Math.floorMod(ordinal() + amount, values.length)];
    }

    public static SortMode byId(String id) {
        if (id != null) {
            String normalized = id.toLowerCase(Locale.ROOT);
            for (SortMode mode : values()) {
                if (mode.id.equals(normalized)) {
                    return mode;
                }
            }
        }
        return DEFAULT;
    }
}
