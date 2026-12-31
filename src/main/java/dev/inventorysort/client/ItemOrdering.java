package dev.inventorysort.client;

import dev.inventorysort.core.NaturalStringComparator;
import dev.inventorysort.core.SortMode;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;

import java.text.Collator;
import java.util.Comparator;
import java.util.Locale;
import java.util.Map;

/**
 * Builds the six built-in Inventory Profiles Next style sort rules:
 * default (creative menu), item name, item ID, numeric item ID, and total
 * count ascending/descending. Ties fall through to damage, displayed name and
 * the remaining components, so the result is deterministic.
 */
final class ItemOrdering {
    private ItemOrdering() {
    }

    static Comparator<ItemProfile> create(SortMode mode, int[] accumulatedCounts) {
        Collator collator = createCollator();
        Map<Item, Integer> creativeOrder = CreativeOrderIndex.current();
        return (left, right) -> compare(mode, left, right, collator, creativeOrder, accumulatedCounts);
    }

    private static Collator createCollator() {
        Minecraft client = Minecraft.getInstance();
        String language = client.options.languageCode == null ? "en_us" : client.options.languageCode;
        try {
            return Collator.getInstance(Locale.forLanguageTag(language.replace('_', '-')));
        } catch (RuntimeException exception) {
            return Collator.getInstance(Locale.ROOT);
        }
    }

    private static int compare(SortMode mode,
                               ItemProfile left,
                               ItemProfile right,
                               Collator collator,
                               Map<Item, Integer> creativeOrder,
                               int[] accumulatedCounts) {
        int result;
        switch (mode) {
            case DEFAULT -> {
                result = compareCustomName(left, right, collator);
                if (result != 0) {
                    return result;
                }
                result = compareCreative(left, right, creativeOrder);
                if (result != 0) {
                    return result;
                }
            }
            case ITEM_NAME -> {
                result = NaturalStringComparator.compare(left.displayName, right.displayName, collator);
                if (result != 0) {
                    return result;
                }
            }
            case ITEM_ID -> {
                result = left.itemId.compareTo(right.itemId);
                if (result != 0) {
                    return result;
                }
            }
            case RAW_ID -> {
                result = Integer.compare(left.rawId, right.rawId);
                if (result != 0) {
                    return result;
                }
            }
            case ACCUMULATED_COUNT_DESCENDING, ACCUMULATED_COUNT_ASCENDING -> {
                boolean descending = mode == SortMode.ACCUMULATED_COUNT_DESCENDING;
                result = descending
                        ? Integer.compare(accumulatedCounts[right.index], accumulatedCounts[left.index])
                        : Integer.compare(accumulatedCounts[left.index], accumulatedCounts[right.index]);
                if (result != 0) {
                    return result;
                }
                // IPN uses @default as the tie-breaker of the count rules.
                result = compareCustomName(left, right, collator);
                if (result != 0) {
                    return result;
                }
                result = compareCreative(left, right, creativeOrder);
                if (result != 0) {
                    return result;
                }
            }
        }

        // Remaining "default components" tie-breakers.
        result = Integer.compare(left.damage, right.damage);
        if (result != 0) {
            return result;
        }
        result = NaturalStringComparator.compare(left.displayName, right.displayName, collator);
        if (result != 0) {
            return result;
        }
        result = Integer.compare(left.rawId, right.rawId);
        if (result != 0) {
            return result;
        }
        result = left.itemId.compareTo(right.itemId);
        if (result != 0) {
            return result;
        }
        result = left.componentsKey.compareTo(right.componentsKey);
        if (result != 0) {
            return result;
        }
        return Integer.compare(left.index, right.index);
    }

    private static int compareCustomName(ItemProfile left, ItemProfile right, Collator collator) {
        boolean leftBlank = left.customName.isBlank();
        boolean rightBlank = right.customName.isBlank();
        if (leftBlank != rightBlank) {
            // Named items sort first (IPN's blank_string = LAST).
            return leftBlank ? 1 : -1;
        }
        if (leftBlank) {
            return 0;
        }
        return NaturalStringComparator.compare(left.customName, right.customName, collator);
    }

    private static int compareCreative(ItemProfile left, ItemProfile right, Map<Item, Integer> creativeOrder) {
        // IPN uses -1 for items missing from the creative search tab.
        return Integer.compare(
                creativeOrder.getOrDefault(left.item, -1),
                creativeOrder.getOrDefault(right.item, -1));
    }
}
