package dev.inventorysort.client;

import dev.inventorysort.core.KeyChord;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Persistent action hotkeys and hold-key modifiers. Defaults mirror IPN
 * 26.4: R / unbound / unbound / R,T / R,C plus Alt, Shift, Ctrl and Caps Lock
 * modifiers. Stored separately from the active sort rule so the mouse wheel
 * cycling of sortMode never clobbers key bindings.
 */
public final class HotkeySettings {
    private static final Logger LOGGER = LoggerFactory.getLogger("inventory-profiles-next-lite");
    private static final String FILE_NAME = "inventory-profiles-next-lite-hotkeys.properties";
    private static final String LEGACY_FILE_NAME = "inventorysort-hotkeys.properties";

    private static final Map<HotkeyAction, KeyChord> CHORDS = new EnumMap<>(HotkeyAction.class);
    private static final Map<ModifierBinding, Integer> MODIFIERS = new EnumMap<>(ModifierBinding.class);
    private static boolean loaded;

    private HotkeySettings() {
    }

    public static KeyChord chord(HotkeyAction action) {
        ensureLoaded();
        return CHORDS.get(action);
    }

    public static void setChord(HotkeyAction action, KeyChord chord) {
        ensureLoaded();
        CHORDS.put(action, chord);
        save();
    }

    public static void clearChord(HotkeyAction action) {
        setChord(action, KeyChord.empty());
    }

    public static int modifierCode(ModifierBinding binding) {
        ensureLoaded();
        return MODIFIERS.get(binding);
    }

    /** keyCode <= 0 (usually -1) means that modifier is unbound. */
    public static void setModifier(ModifierBinding binding, int keyCode) {
        ensureLoaded();
        MODIFIERS.put(binding, keyCode);
        save();
    }

    public static void resetDefaults() {
        loadDefaults();
        loaded = true;
        save();
    }

    /** Used by tests to prove that settings survived a fresh read from disk. */
    public static void reload() {
        loaded = false;
        ensureLoaded();
    }

    public static void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        loadDefaults();
        Path file = configPath();
        boolean migrated = false;
        if (!Files.isRegularFile(file) && Files.isRegularFile(legacyConfigPath())) {
            file = legacyConfigPath();
            migrated = true;
        }
        if (!Files.isRegularFile(file)) {
            return;
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
            for (HotkeyAction action : HotkeyAction.values()) {
                String value = properties.getProperty("hotkey." + action.id());
                if (value != null) {
                    CHORDS.put(action, parseChord(value, action));
                }
            }
            for (ModifierBinding binding : ModifierBinding.values()) {
                String value = properties.getProperty("modifier." + binding.id());
                if (value != null) {
                    try {
                        int code = Integer.parseInt(value.trim());
                        MODIFIERS.put(binding, code < 0 ? -1 : code);
                    } catch (NumberFormatException exception) {
                        LOGGER.warn("Invalid modifier binding for {} in {}; using default", binding.id(), file);
                    }
                }
            }
        } catch (IOException | RuntimeException exception) {
            LOGGER.warn("Could not read {}; using default key bindings", file, exception);
            loadDefaults();
        }
        if (migrated) {
            save();
        }
    }

    private static void loadDefaults() {
        for (HotkeyAction action : HotkeyAction.values()) {
            CHORDS.put(action, action.defaultChord());
        }
        for (ModifierBinding binding : ModifierBinding.values()) {
            MODIFIERS.put(binding, binding.defaultKey());
        }
    }

    private static KeyChord parseChord(String value, HotkeyAction action) {
        if (value.isBlank()) {
            return KeyChord.empty();
        }
        List<Integer> keys = new ArrayList<>();
        for (String part : value.split(",")) {
            try {
                int code = Integer.parseInt(part.trim());
                if (code > 0 && !keys.contains(code)) {
                    keys.add(code);
                }
            } catch (NumberFormatException exception) {
                LOGGER.warn("Invalid hotkey key '{}' for {}; using default", part, action.id());
                return action.defaultChord();
            }
        }
        return KeyChord.ofList(keys);
    }

    private static void save() {
        Path file = configPath();
        Properties properties = new Properties();
        for (HotkeyAction action : HotkeyAction.values()) {
            KeyChord chord = CHORDS.get(action);
            properties.setProperty("hotkey." + action.id(), formatChord(chord));
        }
        for (ModifierBinding binding : ModifierBinding.values()) {
            int code = MODIFIERS.get(binding);
            properties.setProperty("modifier." + binding.id(), Integer.toString(code <= 0 ? -1 : code));
        }
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                properties.store(writer, "IPN Lite - IPN-style key bindings. Key codes are GLFW codes; comma = simultaneous chord, -1 = unbound.");
            }
        } catch (IOException | RuntimeException exception) {
            LOGGER.warn("Could not save key bindings to {}", file, exception);
        }
    }

    private static String formatChord(KeyChord chord) {
        StringBuilder builder = new StringBuilder();
        for (int key : chord.keys()) {
            if (builder.length() > 0) {
                builder.append(',');
            }
            builder.append(key);
        }
        return builder.toString();
    }

    public static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    private static Path legacyConfigPath() {
        return FabricLoader.getInstance().getConfigDir().resolve(LEGACY_FILE_NAME);
    }
}
