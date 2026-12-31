package dev.inventorysort.core;

import java.util.Locale;

public enum SortStyle {
    REGULAR,
    COLUMNS,
    ROWS;

    public String translationKey() {
        return "inventorysort.style." + name().toLowerCase(Locale.ROOT);
    }
}
