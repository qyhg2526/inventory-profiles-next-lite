package dev.inventorysort.client;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Ordering-relevant properties of one mergeable stack type (item plus
 * components). Profiles are canonical per sorting operation: two stacks share
 * a profile object exactly when they can merge.
 */
final class ItemProfile {
    final int index;
    final ItemStack representative;
    final Item item;
    final String itemId;
    final int rawId;
    final String displayName;
    final String customName;
    final int damage;
    final String componentsKey;
    /**
     * Component key with damage removed. IPN's accumulated-count rule treats
     * differently damaged copies of a tool as one item type.
     */
    final ItemStack accumulationKey;

    ItemProfile(int index, ItemStack stack) {
        this.index = index;
        this.representative = stack.copyWithCount(1);
        this.item = stack.getItem();
        this.itemId = BuiltInRegistries.ITEM.getKey(item).toString();
        this.rawId = BuiltInRegistries.ITEM.getId(item);
        this.displayName = representative.getHoverName().getString();
        Component custom = representative.getCustomName();
        this.customName = custom == null ? "" : custom.getString();
        this.damage = representative.getDamageValue();
        this.componentsKey = representative.getComponents().toString();
        this.accumulationKey = representative.copy();
        this.accumulationKey.remove(DataComponents.DAMAGE);
    }
}
