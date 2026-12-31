package dev.inventorysort.client;

import com.mojang.blaze3d.platform.InputConstants;

/**
 * Configurable hold-keys with IPN 26.4 defaults. These correspond to IPN's
 * ModSettings and ScrollSettings hotkeys used by the features implemented here.
 */
public enum ModifierBinding {
    INCLUDE_HOTBAR("include_hotbar", InputConstants.KEY_LALT),
    MOVE_ALL("move_all", InputConstants.KEY_LSHIFT),
    MOVE_FOCUS("move_focus", InputConstants.KEY_LCONTROL),
    MOVE_REFILL("move_refill", InputConstants.KEY_CAPSLOCK),
    SCROLL_FULL_STACK("scroll_full_stack", InputConstants.KEY_LSHIFT),
    SCROLL_DISABLE("scroll_disable", InputConstants.KEY_LCONTROL);

    private final String id;
    private final int defaultKey;

    ModifierBinding(String id, int defaultKey) {
        this.id = id;
        this.defaultKey = defaultKey;
    }

    public String id() {
        return id;
    }

    public int defaultKey() {
        return defaultKey;
    }

    public String translationKey() {
        return "inventorysort.config.modifier." + id;
    }
}
