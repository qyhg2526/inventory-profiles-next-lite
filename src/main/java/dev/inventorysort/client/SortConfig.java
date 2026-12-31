package dev.inventorysort.client;

import dev.inventorysort.core.SortMode;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * The only setting this mod persists: which built-in sort rule is active.
 * There is deliberately no settings screen and no other option.
 */
public final class SortConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("inventory-profiles-next-lite");
    private static final String FILE_NAME = "inventory-profiles-next-lite.properties";
    private static final String LEGACY_FILE_NAME = "inventorysort.properties";
    private static final String KEY = "sortMode";

    private static SortMode mode = SortMode.DEFAULT;
    private static boolean loaded;

    private SortConfig() {
    }

    public static SortMode mode() {
        ensureLoaded();
        return mode;
    }

    public static void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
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
            mode = SortMode.byId(properties.getProperty(KEY));
        } catch (IOException | RuntimeException exception) {
            LOGGER.warn("Could not read {}; using the default sort rule", file, exception);
            mode = SortMode.DEFAULT;
        }
        if (migrated) {
            save();
        }
    }

    /** Scroll down (+1) goes to the next rule, scroll up (-1) to the previous one. */
    public static void cycle(int delta) {
        ensureLoaded();
        mode = mode.next(delta);
        save();
    }

    private static void save() {
        Path file = configPath();
        Properties properties = new Properties();
        properties.setProperty(KEY, mode.id());
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                properties.store(writer, "IPN Lite (inventory-profiles-next-lite) - active sorting rule (change in game with the mouse wheel)");
            }
        } catch (IOException | RuntimeException exception) {
            LOGGER.warn("Could not save the active sort rule to {}", file, exception);
        }
    }

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    private static Path legacyConfigPath() {
        return FabricLoader.getInstance().getConfigDir().resolve(LEGACY_FILE_NAME);
    }
}
