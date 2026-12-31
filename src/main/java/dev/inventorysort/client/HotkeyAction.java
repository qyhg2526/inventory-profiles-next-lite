package dev.inventorysort.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.inventorysort.core.KeyChord;

/** IPN default action hotkeys for the features implemented by this mod. */
public enum HotkeyAction {
    SORT_INVENTORY("sort_inventory", Context.GUI, false, InputConstants.KEY_R),
    SORT_IN_COLUMNS("sort_columns", Context.GUI, false),
    SORT_IN_ROWS("sort_rows", Context.GUI, false),
    // IPN: MOVE_ALL_ITEMS = "R,T", GUI_EXTRA (extra modifier keys allowed).
    MOVE_ITEMS("move_items", Context.GUI, true, InputConstants.KEY_R, InputConstants.KEY_T),
    // IPN: OPEN_CONFIG_MENU = "R,C", INGAME_DEFAULT (no screen open).
    OPEN_CONFIG_MENU("open_config", Context.IN_GAME, false, InputConstants.KEY_R, InputConstants.KEY_C);

    public enum Context {
        GUI,
        IN_GAME
    }

    private final String id;
    private final Context context;
    private final boolean allowExtraKeys;
    private final KeyChord defaultChord;

    HotkeyAction(String id, Context context, boolean allowExtraKeys, int... defaultKeys) {
        this.id = id;
        this.context = context;
        this.allowExtraKeys = allowExtraKeys;
        this.defaultChord = KeyChord.of(defaultKeys);
    }

    public String id() {
        return id;
    }

    public Context context() {
        return context;
    }

    public boolean allowExtraKeys() {
        return allowExtraKeys;
    }

    public KeyChord defaultChord() {
        return defaultChord;
    }

    public String translationKey() {
        return "inventorysort.config.hotkey." + id;
    }

    /** Optional short explanation shown under a row or in the README. */
    public String descriptionKey() {
        return translationKey() + ".tooltip";
    }
}
