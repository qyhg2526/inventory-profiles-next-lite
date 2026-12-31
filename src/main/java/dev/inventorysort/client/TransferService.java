package dev.inventorysort.client;

import dev.inventorysort.core.MoveMode;
import dev.inventorysort.core.MovePolicy;
import dev.inventorysort.mixin.ContainerScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * IPN-compatible quick transfer for an identified rectangular storage area.
 *
 * <p>The two Move buttons follow IPN's defaults: they move only types that
 * already exist on the destination side (Move Matching); Shift moves every
 * eligible stack, Alt includes the hotbar/off-hand, Ctrl (or a stack held on
 * the cursor) restricts to the focused type, and Caps Lock only tops up
 * existing partial stacks.</p>
 *
 * <p>Mouse-wheel scrolling follows IPN's default absolute direction and
 * single-item gesture. Holding Shift over a slot transfers the whole hovered
 * stack into one compatible destination slot.</p>
 *
 * <p>Every change uses ordinary outgoing container clicks; the server remains
 * authoritative.</p>
 */
final class TransferService {
    private static final Logger LOGGER = LoggerFactory.getLogger("inventory-profiles-next-lite");

    private TransferService() {
    }

    /**
     * IPN's MOVE_ALL_ITEMS hotkey. With MOVE_ALL_AT_CURSOR=true (default),
     * hovering a container storage slot moves toward the player; otherwise
     * the move targets the container. Modifier semantics are identical to
     * the Move buttons.
     */
    static boolean moveHotkey(Minecraft client, AbstractContainerScreen<?> screen) {
        if (client.player == null || client.gameMode == null || client.gui.screen() != screen) {
            return false;
        }
        AbstractContainerMenu menu = screen.getMenu();
        SortTarget container = SortTarget.container(client.player, menu);
        if (container == null || SortTarget.player(client.player, menu) == null) {
            return false;
        }
        double mouseX = client.mouseHandler.getScaledXPos(client.getWindow());
        double mouseY = client.mouseHandler.getScaledYPos(client.getWindow());
        Slot hovered = slotAt(screen, mouseX, mouseY);
        boolean toPlayer = hovered != null && container.slots.contains(hovered);
        return moveAll(client, screen, !toPlayer, mouseX, mouseY,
                SortButtons.ModifierKeys.captureCurrent(client));
    }

    /**
     * Move button handler. The IPN modifiers and precedence are evaluated by
     * {@link MovePolicy}; all slot order and click logic is in this class.
     */
    static boolean moveAll(Minecraft client,
                           AbstractContainerScreen<?> screen,
                           boolean toContainer,
                           double mouseX,
                           double mouseY,
                           SortButtons.ModifierKeys keys) {
        if (client.player == null || client.gameMode == null) {
            return false;
        }
        if (client.gui.screen() != screen || screen instanceof CreativeModeInventoryScreen) {
            return false;
        }
        Player player = client.player;
        AbstractContainerMenu menu = screen.getMenu();
        if (player.containerMenu != menu) {
            return false;
        }
        SortTarget container = SortTarget.container(player, menu);
        SortTarget playerMain = SortTarget.player(player, menu);
        if (container == null || playerMain == null) {
            return false;
        }

        // IPN computes "focus" from the cursor stack or hovered slot before
        // the generic tracker cleans the cursor. Capture both before any click.
        ItemStack cursorReference = menu.getCarried().copy();
        MovePolicy policy = MovePolicy.resolve(keys.shift(), keys.alt(), keys.control(),
                keys.capsLock(), !cursorReference.isEmpty());
        ItemStack focusType = ItemStack.EMPTY;
        if (policy.mode() == MoveMode.FOCUS) {
            if (!cursorReference.isEmpty()) {
                focusType = cursorReference.copy();
            } else {
                Slot hovered = slotAt(screen, mouseX, mouseY);
                if (hovered != null && !hovered.getItem().isEmpty()) {
                    focusType = hovered.getItem().copy();
                }
            }
            if (focusType.isEmpty()) {
                return false;
            }
        }

        if (!menu.getCarried().isEmpty() && !SortingService.clearCursor(client, menu)) {
            LOGGER.info("Move not applied: a cursor-held stack could not be put down");
            return false;
        }
        if (!menu.getCarried().isEmpty()) {
            LOGGER.info("Move not applied: the cursor is still holding a stack");
            return false;
        }

        boolean includeExtras = policy.includesHotbarFor(!toContainer);
        List<Slot> sourceSlots = toContainer
                ? playerSlots(player, menu, playerMain, includeExtras)
                : container.slots;
        List<Slot> destinationSlots = toContainer
                ? container.slots
                : playerSlots(player, menu, playerMain, includeExtras);

        // Snapshot of destination types for Move Matching, as IPN does before
        // moving any stack. Full stacks count as a present type.
        List<ItemStack> destinationTypes = new ArrayList<>();
        if (policy.mode() == MoveMode.MATCHING) {
            for (Slot destination : destinationSlots) {
                ItemStack present = destination.getItem();
                if (!present.isEmpty()) {
                    destinationTypes.add(present.copyWithCount(1));
                }
            }
            if (destinationTypes.isEmpty()) {
                LOGGER.info("Move not applied: destination is empty (Move Matching needs an existing destination type)");
                return false;
            }
        }

        boolean movedAny = false;
        for (Slot source : new ArrayList<>(sourceSlots)) {
            if (client.gui.screen() != screen || player.containerMenu != menu) {
                break;
            }
            ItemStack stack = source.getItem();
            if (stack.isEmpty() || stack.getCount() > stack.getMaxStackSize()) {
                continue;
            }
            if (!SortTarget.isUsable(source, player) || !source.mayPickup(player)) {
                continue;
            }
            if (policy.mode() == MoveMode.MATCHING && !containsType(destinationTypes, stack)) {
                continue;
            }
            if (policy.mode() == MoveMode.FOCUS && !ItemStack.isSameItemSameComponents(focusType, stack)) {
                continue;
            }
            if (!hasAcceptableTarget(destinationSlots, stack, player, policy.mode())) {
                continue;
            }
            if (moveStackFully(client, menu, player, source, destinationSlots, policy.mode())) {
                movedAny = true;
            }
        }
        LOGGER.info("Move {}: direction={} hotbar={} screen={}",
                movedAny ? "applied" : "not applied (nothing matched or no room)",
                policy.mode() + (toContainer ? " player->container" : " container->player"),
                includeExtras, screen.getClass().getSimpleName());
        return movedAny;
    }

    /**
     * Picks up one complete source stack, deposits as much as fits into
     * compatible destinations, and puts any remainder back into the source
     * slot it came from. Empty destination slots are allowed for every mode
     * except REFILL, which visits only existing non-full partial stacks.
     */
    private static boolean moveStackFully(Minecraft client,
                                          AbstractContainerMenu menu,
                                          Player player,
                                          Slot source,
                                          List<Slot> destinationSlots,
                                          MoveMode mode) {
        click(client, menu, player, source, 0);
        if (menu.getCarried().isEmpty()) {
            return false;
        }
        boolean changed = false;
        for (Slot destination : new ArrayList<>(destinationSlots)) {
            ItemStack carried = menu.getCarried();
            if (carried.isEmpty()) {
                break;
            }
            if (!canDeposit(destination, carried, player, mode)) {
                continue;
            }
            ItemStack before = destination.getItem().copy();
            click(client, menu, player, destination, 0);
            ItemStack after = destination.getItem();
            if (after.isEmpty() != before.isEmpty() || after.getCount() != before.getCount()) {
                changed = true;
            }
        }
        if (!menu.getCarried().isEmpty()) {
            // The destination has no more room: restore the undeliverable
            // remainder into the just-emptied source slot, never dropping it.
            click(client, menu, player, source, 0);
            if (!menu.getCarried().isEmpty()) {
                LOGGER.warn("Move left items on the cursor after the source slot refused its remainder");
            }
        }
        return changed;
    }

    /** Hotbar + off-hand appended to the normal 27-slot main inventory. */
    private static List<Slot> playerSlots(Player player,
                                           AbstractContainerMenu menu,
                                           SortTarget main,
                                           boolean includeExtras) {
        if (!includeExtras) {
            return main.slots;
        }
        List<Slot> slots = new ArrayList<>(main.slots);
        Inventory inventory = player.getInventory();
        for (Slot slot : menu.slots) {
            if (slot.container == inventory) {
                int index = slot.getContainerSlot();
                if ((index >= 0 && index < 9) || index == 40) {
                    slots.add(slot);
                }
            }
        }
        return slots;
    }

    private static boolean containsType(List<ItemStack> types, ItemStack stack) {
        for (ItemStack type : types) {
            if (ItemStack.isSameItemSameComponents(type, stack)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasAcceptableTarget(List<Slot> destinations,
                                               ItemStack stack,
                                               Player player,
                                               MoveMode mode) {
        for (Slot destination : destinations) {
            if (canDeposit(destination, stack, player, mode)) {
                return true;
            }
        }
        return false;
    }

    private static boolean canDeposit(Slot destination,
                                      ItemStack stack,
                                      Player player,
                                      MoveMode mode) {
        if (destination == null || !SortTarget.isUsable(destination, player)
                || !destination.mayPlace(stack)) {
            return false;
        }
        int limit = destination.getMaxStackSize(stack);
        if (limit <= 0) {
            return false;
        }
        ItemStack present = destination.getItem();
        if (present.isEmpty()) {
            return mode != MoveMode.REFILL;
        }
        if (!ItemStack.isSameItemSameComponents(present, stack)) {
            return false;
        }
        int targetLimit = Math.min(present.getMaxStackSize(), limit);
        return present.getCount() < targetLimit;
    }

    /**
     * Mouse-wheel transfer on an item slot (default absolute IPN direction):
     * up moves toward the container, down moves toward the player. Without
     * Shift one item is moved; with Shift one whole hovered-type stack is
     * moved into one compatible destination slot. Ctrl temporarily leaves the
     * wheel to vanilla.
     */
    static boolean scrollTransfer(Minecraft client,
                                  AbstractContainerScreen<?> screen,
                                  double mouseX,
                                  double mouseY,
                                  double verticalAmount) {
        if (verticalAmount == 0.0 || HotkeyManager.isModifierHeld(ModifierBinding.SCROLL_DISABLE)
                || client.player == null || client.gameMode == null
                || client.gui.screen() != screen || screen instanceof CreativeModeInventoryScreen) {
            return false;
        }
        Player player = client.player;
        AbstractContainerMenu menu = screen.getMenu();
        if (player.containerMenu != menu || !menu.getCarried().isEmpty()) {
            // A held cursor stack is not part of the implemented scroll subset.
            return false;
        }
        SortTarget container = SortTarget.container(player, menu);
        SortTarget playerMain = SortTarget.player(player, menu);
        if (container == null || playerMain == null) {
            return false;
        }
        Slot hovered = slotAt(screen, mouseX, mouseY);
        if (hovered == null || hovered.getItem().isEmpty()) {
            return false;
        }
        ItemStack reference = hovered.getItem();

        boolean toContainer = verticalAmount > 0.0;
        List<Slot> sourceSlots = toContainer
                ? playerSlots(player, menu, playerMain, HotkeyManager.isModifierHeld(ModifierBinding.INCLUDE_HOTBAR))
                : container.slots;
        List<Slot> targetSlots = toContainer
                ? container.slots
                : playerSlots(player, menu, playerMain, HotkeyManager.isModifierHeld(ModifierBinding.INCLUDE_HOTBAR));

        Slot source = null;
        if (sourceSlots.contains(hovered) && canTakeOne(hovered, reference, player)) {
            source = hovered;
        }
        if (source == null) {
            for (Slot candidate : sourceSlots) {
                if (canTakeOne(candidate, reference, player)) {
                    source = candidate;
                    break;
                }
            }
        }
        if (source == null) {
            return false;
        }

        if (HotkeyManager.isModifierHeld(ModifierBinding.SCROLL_FULL_STACK)) {
            return scrollWholeStack(client, menu, player, source, targetSlots);
        }
        return scrollSingleItem(client, menu, player, source, targetSlots);
    }

    /**
     * IPN Shift+wheel semantics: the hovered stack is picked up and left
     * clicked onto one target slot (an existing partial stack first, else an
     * empty slot); the remainder, if any, returns to its source.
     */
    private static boolean scrollWholeStack(Minecraft client,
                                            AbstractContainerMenu menu,
                                            Player player,
                                            Slot source,
                                            List<Slot> targetSlots) {
        Slot target = null;
        for (Slot candidate : targetSlots) {
            if (canAcceptPartial(candidate, source.getItem(), player)) {
                target = candidate;
                break;
            }
        }
        if (target == null) {
            for (Slot candidate : targetSlots) {
                if (canAcceptEmpty(candidate, source.getItem(), player)) {
                    target = candidate;
                    break;
                }
            }
        }
        if (target == null) {
            return false;
        }
        click(client, menu, player, source, 0);
        if (menu.getCarried().isEmpty()) {
            return false;
        }
        click(client, menu, player, target, 0);
        if (!menu.getCarried().isEmpty()) {
            click(client, menu, player, source, 0);
        }
        return true;
    }

    /**
     * IPN single-item wheel semantics: pick a source of the hovered type,
     * pick the first existing non-full partial destination of that type or
     * otherwise the first acceptable empty slot, then use a one-item
     * right-click click sequence. A one-item stack is placed as a whole.
     */
    private static boolean scrollSingleItem(Minecraft client,
                                            AbstractContainerMenu menu,
                                            Player player,
                                            Slot source,
                                            List<Slot> targetSlots) {
        ItemStack sourceStack = source.getItem();
        if (sourceStack.getCount() > sourceStack.getMaxStackSize()) {
            return false;
        }
        Slot target = null;
        for (Slot candidate : targetSlots) {
            if (candidate != source && canAcceptPartial(candidate, sourceStack, player)) {
                target = candidate;
                break;
            }
        }
        if (target == null) {
            for (Slot candidate : targetSlots) {
                if (candidate != source && canAcceptEmpty(candidate, sourceStack, player)) {
                    target = candidate;
                    break;
                }
            }
        }
        if (target == null) {
            return false;
        }

        if (sourceStack.getCount() == 1) {
            click(client, menu, player, source, 0);
            if (menu.getCarried().isEmpty()) {
                return false;
            }
            click(client, menu, player, target, 0);
        } else {
            // Pick up the stack, right-click to leave exactly one item in the
            // target, then put the remainder back into the source slot.
            click(client, menu, player, source, 0);
            if (menu.getCarried().isEmpty()) {
                return false;
            }
            click(client, menu, player, target, 1);
            if (!menu.getCarried().isEmpty()) {
                click(client, menu, player, source, 0);
            }
        }
        return true;
    }

    private static void click(Minecraft client,
                              AbstractContainerMenu menu,
                              Player player,
                              Slot slot,
                              int button) {
        client.gameMode.handleContainerInput(
                menu.containerId, slot.index, button, ContainerInput.PICKUP, player);
    }

    private static boolean canTakeOne(Slot slot, ItemStack reference, Player player) {
        if (slot == null || !SortTarget.isUsable(slot, player) || !slot.mayPickup(player)) {
            return false;
        }
        ItemStack stack = slot.getItem();
        return !stack.isEmpty()
                && ItemStack.isSameItemSameComponents(stack, reference)
                && stack.getCount() <= stack.getMaxStackSize();
    }

    private static boolean canAcceptPartial(Slot slot, ItemStack reference, Player player) {
        if (!canAcceptBase(slot, reference, player)) {
            return false;
        }
        ItemStack present = slot.getItem();
        if (present.isEmpty() || !ItemStack.isSameItemSameComponents(present, reference)) {
            return false;
        }
        int limit = Math.min(present.getMaxStackSize(), slot.getMaxStackSize(reference));
        return present.getCount() < limit;
    }

    private static boolean canAcceptEmpty(Slot slot, ItemStack reference, Player player) {
        return canAcceptBase(slot, reference, player) && slot.getItem().isEmpty();
    }

    private static boolean canAcceptBase(Slot slot, ItemStack reference, Player player) {
        return slot != null && SortTarget.isUsable(slot, player) && slot.mayPlace(reference)
                && slot.getMaxStackSize(reference) > 0;
    }

    /**
     * Finds the active menu slot under a GUI-space point using the same
     * 16x16 cell geometry as AbstractContainerScreen's hover detection.
     */
    static Slot slotAt(AbstractContainerScreen<?> screen, double mouseX, double mouseY) {
        ContainerScreenAccessor geometry = (ContainerScreenAccessor) screen;
        int guiX = (int) Math.floor(mouseX) - geometry.inventorysort$getLeftPos();
        int guiY = (int) Math.floor(mouseY) - geometry.inventorysort$getTopPos();
        for (Slot slot : screen.getMenu().slots) {
            if (slot.isActive()
                    && guiX >= slot.x && guiX < slot.x + 16
                    && guiY >= slot.y && guiY < slot.y + 16) {
                return slot;
            }
        }
        return null;
    }
}
