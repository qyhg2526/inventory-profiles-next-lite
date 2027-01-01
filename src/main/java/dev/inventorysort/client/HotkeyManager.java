package dev.inventorysort.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.inventorysort.core.KeyChord;
import dev.inventorysort.core.SortStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractTextAreaWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Global GUI key tracker modelled on IPN's GlobalInputHandler. Tracks the
 * ordered pressed-key list so chords are simultaneous modifiers (R,T), not
 * alternative bindings. Single-key sort hotkeys require an exact match;
 * MOVE_ITEMS is GUI_EXTRA and matches the latest keys as a suffix.
 */
public final class HotkeyManager {
    private static final int GLFW_RELEASE = 0;
    private static final int GLFW_PRESS = 1;
    private static final List<Integer> pressed = new ArrayList<>();
    private static Screen lastScreen;

    private HotkeyManager() {
    }

    /**
     * @param action GLFW PRESS / RELEASE / REPEAT
     * @param key    InputConstants key value (GLFW key code for keyboard keys)
     * @return true when a configured hotkey consumed this event
     */
    public static boolean onKey(Minecraft client, int action, int key) {
        if (action == GLFW_RELEASE) {
            trackScreen(client.gui.screen());
            pressed.remove(Integer.valueOf(key));
            return false;
        }
        if (action != GLFW_PRESS) {
            return false;
        }
        Screen screen = client.gui.screen();
        trackScreen(screen);
        if (screen instanceof ModConfigScreen) {
            return false;
        }
        if (screen != null && hasFocusedTextInput(screen)) {
            return false;
        }
        if (!pressed.contains(key)) {
            pressed.add(key);
        }

        for (HotkeyAction hotkey : HotkeyAction.values()) {
            if (!isContextAllowed(hotkey, screen)) {
                continue;
            }
            KeyChord chord = HotkeySettings.chord(hotkey);
            boolean match = hotkey.allowExtraKeys()
                    ? chord.matchesSuffix(pressed)
                    : chord.matchesExact(pressed);
            if (match) {
                perform(client, screen, hotkey);
                return true;
            }
        }
        return false;
    }

    private static void trackScreen(Screen screen) {
        if (screen == lastScreen) {
            return;
        }
        // Keep physically held keys across a screen transition (for example
        // Alt held before opening the inventory), drop keys that were only
        // synthetic or stale.
        pressed.removeIf(code -> !InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), code));
        lastScreen = screen;
    }

    private static boolean isContextAllowed(HotkeyAction hotkey, Screen screen) {
        return switch (hotkey.context()) {
            case IN_GAME -> screen == null;
            case GUI -> screen instanceof AbstractContainerScreen<?>;
        };
    }

    private static boolean hasFocusedTextInput(Screen screen) {
        Object focused = screen.getFocused();
        return focused instanceof EditBox || focused instanceof AbstractTextAreaWidget;
    }

    private static void perform(Minecraft client, Screen screen, HotkeyAction hotkey) {
        if (hotkey == HotkeyAction.OPEN_CONFIG_MENU) {
            client.gui.setScreen(new ModConfigScreen(null));
            return;
        }
        if (!(screen instanceof AbstractContainerScreen<?> containerScreen)) {
            return;
        }
        switch (hotkey) {
            case SORT_INVENTORY -> SortingService.sortAtCursor(client, containerScreen, SortStyle.REGULAR);
            case SORT_IN_COLUMNS -> SortingService.sortAtCursor(client, containerScreen, SortStyle.COLUMNS);
            case SORT_IN_ROWS -> SortingService.sortAtCursor(client, containerScreen, SortStyle.ROWS);
            case MOVE_ITEMS -> TransferService.moveHotkey(client, containerScreen);
            default -> throw new IllegalStateException("Unexpected hotkey: " + hotkey);
        }
    }

    public static boolean isKeyHeld(int keyCode) {
        return keyCode > 0 && pressed.contains(keyCode);
    }

    public static boolean isModifierHeld(ModifierBinding binding) {
        return isKeyHeld(HotkeySettings.modifierCode(binding));
    }

    public static List<Integer> pressedKeys() {
        return List.copyOf(pressed);
    }

    /** Clear transient state when a test closes its world or a screen is torn down. */
    public static void resetState() {
        pressed.clear();
        lastScreen = null;
    }

    public static Component displayChord(KeyChord chord) {
        if (chord.isEmpty()) {
            return Component.translatable("inventorysort.config.unbound");
        }
        Component result = Component.empty();
        boolean first = true;
        for (int key : chord.keys()) {
            if (!first) {
                result = result.copy().append(Component.literal(" + "));
            }
            result = result.copy().append(InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName());
            first = false;
        }
        return result;
    }

    public static Component displayModifier(int keyCode) {
        if (keyCode <= 0) {
            return Component.translatable("inventorysort.config.unbound");
        }
        return InputConstants.Type.KEYSYM.getOrCreate(keyCode).getDisplayName();
    }
}
