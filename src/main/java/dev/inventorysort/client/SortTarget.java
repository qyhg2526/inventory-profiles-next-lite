package dev.inventorysort.client;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

/**
 * A concrete set of slots to sort, in display order (top-to-bottom, then
 * left-to-right), plus its grid dimensions when it is a full rectangle.
 */
final class SortTarget {
    private static final Comparator<Slot> DISPLAY_ORDER =
            Comparator.comparingInt((Slot slot) -> slot.y).thenComparingInt(slot -> slot.x);

    final List<Slot> slots;
    final int width;
    final int height;
    final boolean rectangular;

    private SortTarget(List<Slot> slots, int width, int height, boolean rectangular) {
        this.slots = List.copyOf(slots);
        this.width = width;
        this.height = height;
        this.rectangular = rectangular;
    }

    /**
     * The 27 main player-inventory slots (hotbar, armor and off-hand are
     * deliberately not part of this area, matching IPN's default behavior).
     */
    static SortTarget player(Player player, AbstractContainerMenu menu) {
        List<Slot> candidates = new ArrayList<>();
        for (Slot slot : menu.slots) {
            if (slot.container instanceof Inventory
                    && slot.getContainerSlot() >= 9
                    && slot.getContainerSlot() < 36
                    && isUsable(slot, player)) {
                candidates.add(slot);
            }
        }
        if (candidates.size() != 27) {
            return null;
        }
        candidates.sort(DISPLAY_ORDER);
        Grid grid = gridOf(candidates);
        if (grid == null || grid.width != 9 || grid.height != 3) {
            return null;
        }
        return new SortTarget(candidates, 9, 3, true);
    }

    /**
     * Detects a storage area without knowing every vanilla or modded menu
     * class: all non-player slots must be usable and together form one full
     * rectangle. Crafting grids, furnaces, anvils, traders and similar menus
     * have extra/sparse slots and are therefore rejected rather than guessed.
     * Hopper-like one-dimensional containers are still sortable in plain
     * display order, but have no meaningful row/column grouping.
     */
    static SortTarget container(Player player, AbstractContainerMenu menu) {
        List<Slot> nonPlayer = new ArrayList<>();
        List<Slot> usable = new ArrayList<>();
        for (Slot slot : menu.slots) {
            if (slot.container instanceof Inventory) {
                continue;
            }
            nonPlayer.add(slot);
            if (isUsable(slot, player)) {
                usable.add(slot);
            }
        }
        if (nonPlayer.isEmpty() || usable.size() != nonPlayer.size() || usable.size() < 4) {
            return null;
        }
        usable.sort(DISPLAY_ORDER);
        Grid grid = gridOf(usable);
        if (grid == null) {
            return null;
        }
        if (grid.width == 1 || grid.height == 1) {
            return new SortTarget(usable, usable.size(), 1, false);
        }
        return new SortTarget(usable, grid.width, grid.height, true);
    }

    static boolean isUsable(Slot slot, Player player) {
        return slot.isActive()
                && slot.x >= 0
                && slot.y >= 0
                && slot.mayPickup(player)
                && !slot.isFake();
    }

    private static Grid gridOf(List<Slot> sortedSlots) {
        if (sortedSlots.isEmpty()) {
            return null;
        }
        List<Integer> xs = new ArrayList<>(new TreeSet<>(sortedSlots.stream().map(slot -> slot.x).toList()));
        List<Integer> ys = new ArrayList<>(new TreeSet<>(sortedSlots.stream().map(slot -> slot.y).toList()));
        int width = xs.size();
        int height = ys.size();
        if (width * height != sortedSlots.size()) {
            return null;
        }
        boolean[] seen = new boolean[sortedSlots.size()];
        for (Slot slot : sortedSlots) {
            int xIndex = xs.indexOf(slot.x);
            int yIndex = ys.indexOf(slot.y);
            int index = yIndex * width + xIndex;
            if (index < 0 || index >= seen.length || seen[index]) {
                return null;
            }
            seen[index] = true;
        }
        return new Grid(width, height);
    }

    private record Grid(int width, int height) {
    }
}
