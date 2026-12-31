package dev.inventorysort;

import dev.inventorysort.client.SortConfig;
import net.fabricmc.api.ClientModInitializer;

public final class InventorySortMod implements ClientModInitializer {
    public static final String MOD_ID = "inventory-profiles-next-lite";

    @Override
    public void onInitializeClient() {
        // The only persisted preference is the active built-in sort rule.
        // The sort buttons themselves are attached by the HandledScreen mixin.
        SortConfig.ensureLoaded();
    }
}
