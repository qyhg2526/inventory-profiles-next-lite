package dev.inventorysort.client;

import dev.inventorysort.core.SortClick;
import dev.inventorysort.core.SortEngine;
import dev.inventorysort.core.SortMode;
import dev.inventorysort.core.SortPlan;
import dev.inventorysort.core.SortStack;
import dev.inventorysort.core.SortStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Connects the pure sorting planner to a real open container screen.
 *
 * <p>Only PICKUP clicks on the selected sort area (and, when needed, on the
 * player's own main inventory to put down a held stack first) are sent. The
 * server remains the authority for every move.</p>
 */
public final class SortingService {
    private static final Logger LOGGER = LoggerFactory.getLogger("inventory-profiles-next-lite");

    private SortingService() {
    }

    public static boolean sort(Minecraft client,
                               AbstractContainerScreen<?> screen,
                               SortStyle style) {
        return sort(client, screen, style, false);
    }

    /**
     * Sorts one explicit side of the screen. playerSide=true always targets
     * the player's 27 main-inventory slots (even while a storage container is
     * open); playerSide=false sorts the storage area when one is present and
     * falls back to the player inventory otherwise.
     */
    public static boolean sort(Minecraft client,
                               AbstractContainerScreen<?> screen,
                               SortStyle style,
                               boolean playerSide) {
        if (client.player == null || client.gameMode == null) {
            return skip("no local player or game mode");
        }
        if (client.gui.screen() != screen) {
            return skip("the container screen is no longer current");
        }
        Player player = client.player;
        boolean creative = screen instanceof CreativeModeInventoryScreen;
        if (creative && !((CreativeModeInventoryScreen) screen).isInventoryOpen()) {
            return skip("the Creative inventory's survival-inventory tab is not open");
        }
        // The Creative inventory's ItemPickerMenu is a client-side item grid.
        // Sorting the player's inventory while that screen is open must use
        // the player's real InventoryMenu slot ids (which is also what the
        // server's containerId 0 expects), just as IPN does.
        AbstractContainerMenu menu = creative ? player.inventoryMenu : screen.getMenu();
        if (!creative && player.containerMenu != menu) {
            return skip("the screen menu is not the player's active menu");
        }

        // IPN puts a held stack down before sorting. We only do so in the
        // player's own inventory and abort (after the safe partial merges, if
        // any) if there is no room; we never guess at special container slots.
        if (!menu.getCarried().isEmpty() && !clearCursor(client, menu)) {
            return skip("a cursor-held stack could not be put down");
        }
        if (!menu.getCarried().isEmpty()) {
            return skip("the cursor is still holding a stack");
        }

        SortTarget target = resolveTarget(player, menu, playerSide);
        if (target == null) {
            return skip("no sortable player inventory or rectangular storage area was found");
        }
        SortMode mode = SortConfig.mode();

        List<ItemProfile> profiles = new ArrayList<>();
        List<SortStack<ItemProfile>> source = new ArrayList<>(target.slots.size());
        for (Slot slot : target.slots) {
            if (!SortTarget.isUsable(slot, player)) {
                return skip("a sort-area slot is disabled or cannot be used");
            }
            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) {
                source.add(SortStack.empty());
                continue;
            }
            // Overstacked or specially capped slots are left untouched: the
            // click planner assumes ordinary [1..maxCount] stacks.
            if (stack.getCount() > stack.getMaxStackSize()
                    || slot.getMaxStackSize(stack) < stack.getMaxStackSize()) {
                return skip("a stack is overstacked or the slot caps its stack size");
            }
            ItemProfile profile = null;
            for (ItemProfile candidate : profiles) {
                if (ItemStack.isSameItemSameComponents(candidate.representative, stack)) {
                    profile = candidate;
                    break;
                }
            }
            if (profile == null) {
                profile = new ItemProfile(profiles.size(), stack);
                profiles.add(profile);
            }
            source.add(SortStack.of(profile, stack.getCount(), stack.getMaxStackSize()));
        }
        if (profiles.isEmpty()) {
            return skip("the sort area is empty");
        }

        // A planner swap is only valid if every slot of the sort area accepts
        // every item type in that area at the item's full stack size. This
        // rejects e.g. moving a shulker box into a shulker box's storage
        // slots, or a modded slot whose per-slot stack cap is smaller.
        for (Slot slot : target.slots) {
            for (ItemProfile profile : profiles) {
                if (!slot.mayPlace(profile.representative)
                        || slot.getMaxStackSize(profile.representative) < profile.representative.getMaxStackSize()) {
                    return skip("not every sort-area slot accepts every present item at full stack size");
                }
            }
        }

        int[] accumulatedCounts = new int[profiles.size()];
        if (mode == SortMode.ACCUMULATED_COUNT_DESCENDING
                || mode == SortMode.ACCUMULATED_COUNT_ASCENDING) {
            for (SortStack<ItemProfile> stack : source) {
                if (stack.isEmpty()) {
                    continue;
                }
                for (ItemProfile profile : profiles) {
                    if (ItemStack.isSameItemSameComponents(
                            profile.accumulationKey, stack.key().accumulationKey)) {
                        accumulatedCounts[profile.index] += stack.count();
                    }
                }
            }
        }

        SortPlan<ItemProfile> plan;
        try {
            Comparator<ItemProfile> order = ItemOrdering.create(mode, accumulatedCounts);
            SortStyle effectiveStyle = target.rectangular ? style : SortStyle.REGULAR;
            List<SortStack<ItemProfile>> goal = SortEngine.buildGoal(
                    source, target.width, target.height, order, effectiveStyle);
            plan = SortEngine.plan(source, goal);
        } catch (RuntimeException exception) {
            // Never send a half-understood click plan: planning is side-effect
            // free and any unexpected state simply leaves the inventory as-is.
            LOGGER.warn("Skipping inventory sort because the layout could not be planned", exception);
            return false;
        }

        for (SortClick click : plan.clicks()) {
            if (client.gui.screen() != screen || (!creative && player.containerMenu != menu)) {
                return false;
            }
            Slot slot = target.slots.get(click.slot());
            client.gameMode.handleContainerInput(
                    menu.containerId, slot.index, click.button(), ContainerInput.PICKUP, player);
        }
        LOGGER.info("Sort applied: style={} side={} screen={} slots={} clicks={}",
                style, playerSide ? "player" : "container-or-player", screen.getClass().getSimpleName(),
                target.slots.size(), plan.clicks().size());
        return true;
    }

    /**
     * IPN's SORT_AT_CURSOR behaviour: sorting follows the GUI side under the
     * mouse. The player side is everything from the player-side button row
     * down through the main inventory/hotbar; the storage area above belongs
     * to the container. Outside the GUI the historical container preference
     * is kept.
     */
    public static boolean sortAtCursor(Minecraft client,
                                       AbstractContainerScreen<?> screen,
                                       SortStyle style) {
        double mouseX = client.mouseHandler.getScaledXPos(client.getWindow());
        double mouseY = client.mouseHandler.getScaledYPos(client.getWindow());
        boolean playerSide = SortButtons.isPlayerSideArea(screen, mouseX, mouseY);
        return sort(client, screen, style, playerSide);
    }

    /** Whether this screen has a detected rectangular storage area to sort. */
    static boolean hasContainerTarget(Player player, AbstractContainerMenu menu) {
        return SortTarget.container(player, menu) != null;
    }

    private static boolean skip(String reason) {
        LOGGER.info("Sort not applied: {}", reason);
        return false;
    }

    private static SortTarget resolveTarget(Player player, AbstractContainerMenu menu, boolean playerSide) {
        // On storage screens the player-side button group always sorts the
        // player's 27 main slots, while the container-side group sorts the
        // storage area. Screens without a detected storage target only have
        // the player-side buttons/actions.
        if (playerSide) {
            return SortTarget.player(player, menu);
        }
        SortTarget container = SortTarget.container(player, menu);
        if (container != null) {
            return container;
        }
        // All other screens with the player's normal main inventory (crafting
        // table, furnace, anvil, enchanting, trading, ...): sort those 27
        // player slots. The ordinary InventoryMenu and the creative screen
        // (which passes the real InventoryMenu here) also use this branch.
        return SortTarget.player(player, menu);
    }

    /**
     * Puts a held cursor stack into ordinary player inventory space so the
     * cursor is free for the planning swaps. Matching partial stacks are tried
     * before empty slots, mirroring the normal "pick up and put down" intent.
     */
    /** Shared with the move-all buttons: put a held stack into safe player space. */
    static boolean clearCursor(Minecraft client, AbstractContainerMenu menu) {
        Player player = client.player;
        if (player == null || client.gameMode == null) {
            return false;
        }
        List<Slot> candidates = new ArrayList<>();
        Inventory inventory = player.getInventory();
        List<Integer> inventoryIndexes = new ArrayList<>();
        // main hand, off-hand, rest of the hotbar, then main storage
        inventoryIndexes.add(inventory.getSelectedSlot());
        inventoryIndexes.add(40);
        for (int i = 0; i < 9; i++) {
            if (i != inventory.getSelectedSlot()) {
                inventoryIndexes.add(i);
            }
        }
        for (int i = 9; i < 36; i++) {
            inventoryIndexes.add(i);
        }
        for (int inventoryIndex : inventoryIndexes) {
            for (Slot slot : menu.slots) {
                if (slot.container == inventory && slot.getContainerSlot() == inventoryIndex) {
                    addCursorCandidate(candidates, slot, player);
                    break;
                }
            }
        }

        for (int pass = 0; pass < 2; pass++) {
            for (Slot slot : candidates) {
                ItemStack cursor = menu.getCarried();
                if (cursor.isEmpty()) {
                    return true;
                }
                if (!SortTarget.isUsable(slot, player) || !slot.mayPlace(cursor)) {
                    continue;
                }
                ItemStack inSlot = slot.getItem();
                if (pass == 0) {
                    int slotLimit = Math.min(inSlot.getMaxStackSize(), slot.getMaxStackSize(cursor));
                    if (inSlot.isEmpty()
                            || !ItemStack.isSameItemSameComponents(inSlot, cursor)
                            || inSlot.getCount() >= slotLimit) {
                        continue;
                    }
                } else if (!inSlot.isEmpty()) {
                    continue;
                }
                client.gameMode.handleContainerInput(
                        menu.containerId, slot.index, 0, ContainerInput.PICKUP, player);
            }
        }
        return menu.getCarried().isEmpty();
    }

    private static void addCursorCandidate(List<Slot> candidates, Slot slot, Player player) {
        if (slot != null
                && slot.container instanceof Inventory
                && SortTarget.isUsable(slot, player)
                && !candidates.contains(slot)) {
            candidates.add(slot);
        }
    }
}
