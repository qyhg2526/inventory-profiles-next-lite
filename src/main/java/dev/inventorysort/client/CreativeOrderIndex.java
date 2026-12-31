package dev.inventorysort.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Returns each item's position in the creative search tab, which is what
 * Inventory Profiles Next's "Default (Creative Menu)" rule orders by.
 */
final class CreativeOrderIndex {
    private static final Logger LOGGER = LoggerFactory.getLogger("inventory-profiles-next-lite");

    private static WeakReference<ClientPacketListener> cachedConnection = new WeakReference<>(null);
    private static Map<Item, Integer> order = Collections.emptyMap();

    private CreativeOrderIndex() {
    }

    static Map<Item, Integer> current() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return Collections.emptyMap();
        }
        ClientPacketListener connection = client.player.connection;
        if (connection != cachedConnection.get()) {
            rebuild(connection);
        }
        return order;
    }

    private static void rebuild(ClientPacketListener connection) {
        Map<Item, Integer> rebuilt = new IdentityHashMap<>();
        try {
            CreativeModeTabs.tryRebuildTabContents(
                    connection.enabledFeatures(), false, connection.registryAccess());
            int index = 0;
            for (ItemStack stack : CreativeModeTabs.searchTab().getSearchTabDisplayItems()) {
                if (!stack.isEmpty()) {
                    rebuilt.putIfAbsent(stack.getItem(), index);
                }
                index++;
            }
        } catch (RuntimeException exception) {
            LOGGER.warn("Could not build the creative-menu order for sorting; falling back to item IDs", exception);
            rebuilt.clear();
        }
        order = rebuilt;
        cachedConnection = new WeakReference<>(connection);
    }
}
