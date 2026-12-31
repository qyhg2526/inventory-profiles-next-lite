package dev.inventorysort.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;

import java.lang.ref.WeakReference;
import java.util.List;

/**
 * IPN-style "swipe move": hold Shift, press the left mouse button on a slot
 * and drag across further slots. Every newly entered allowed slot receives an
 * ordinary vanilla QUICK_MOVE (shift-click), so whole stacks move to the other
 * side while the server remains authoritative. Only storage-container screens
 * have a swipe target; hotbar and main-inventory slots are both valid sources.
 */
public final class SwipeTransfer {
    private static WeakReference<AbstractContainerScreen<?>> activeScreen = new WeakReference<>(null);
    private static int lastSlot = -1;

    private SwipeTransfer() {
    }

    public static boolean mouseClicked(AbstractContainerScreen<?> screen, MouseButtonEvent event) {
        Minecraft client = Minecraft.getInstance();
        if (!event.isLeftMouse() || !shiftDown(client, event)) {
            return false;
        }
        if (client.player == null || client.gameMode == null || client.gui.screen() != screen) {
            return false;
        }
        if (screen instanceof CreativeModeInventoryScreen) {
            return false;
        }
        Player player = client.player;
        AbstractContainerMenu menu = screen.getMenu();
        if (player.containerMenu != menu || !menu.getCarried().isEmpty()) {
            return false;
        }
        SortTarget container = SortTarget.container(player, menu);
        if (container == null) {
            return false;
        }
        Slot slot = TransferService.slotAt(screen, event.x(), event.y());
        if (!canSwipeSlot(slot, player, container)) {
            return false;
        }
        quickMove(client, menu, player, slot);
        activeScreen = new WeakReference<>(screen);
        lastSlot = slot.index;
        return true;
    }

    public static boolean mouseDragged(AbstractContainerScreen<?> screen, MouseButtonEvent event) {
        if (activeScreen.get() != screen) {
            return false;
        }
        Minecraft client = Minecraft.getInstance();
        if (!event.isLeftMouse() || !shiftDown(client, event)
                || client.player == null || client.gameMode == null
                || client.gui.screen() != screen) {
            clear();
            return false;
        }
        Player player = client.player;
        AbstractContainerMenu menu = screen.getMenu();
        if (player.containerMenu != menu || !menu.getCarried().isEmpty()) {
            clear();
            return false;
        }
        SortTarget container = SortTarget.container(player, menu);
        if (container == null) {
            clear();
            return false;
        }
        Slot slot = TransferService.slotAt(screen, event.x(), event.y());
        if (slot != null && slot.index != lastSlot && canSwipeSlot(slot, player, container)) {
            lastSlot = slot.index;
            quickMove(client, menu, player, slot);
        }
        // The gesture is active: keep the vanilla drag handling from acting
        // on the canceled initial click and swallow this drag event.
        return true;
    }

    public static void mouseReleased(AbstractContainerScreen<?> screen, MouseButtonEvent event) {
        if (activeScreen.get() == screen) {
            clear();
        }
    }

    private static void clear() {
        activeScreen = new WeakReference<>(null);
        lastSlot = -1;
    }

    private static boolean shiftDown(Minecraft client, MouseButtonEvent event) {
        // Real SDL mouse events carry modifier bits; Fabric's client gametest
        // injects mouse events with a zero modifier mask, so also consult the
        // held sneak/shift key mapping. Either signal means Shift is down.
        return event.hasShiftDown()
                || HotkeyManager.isKeyHeld(InputConstants.KEY_LSHIFT)
                || HotkeyManager.isKeyHeld(InputConstants.KEY_RSHIFT)
                || (client.options != null && client.options.keyShift.isDown());
    }

    private static boolean canSwipeSlot(Slot slot, Player player, SortTarget container) {
        if (slot == null || slot.getItem().isEmpty()
                || !SortTarget.isUsable(slot, player) || !slot.mayPickup(player)) {
            return false;
        }
        if (container.slots.contains(slot)) {
            return true;
        }
        // Player side: main inventory (9..35) plus hotbar (0..8), but not
        // armor/off-hand/crafting/special slots.
        if (slot.container instanceof Inventory) {
            int index = slot.getContainerSlot();
            return index >= 0 && index < 36;
        }
        return false;
    }

    private static void quickMove(Minecraft client,
                                  AbstractContainerMenu menu,
                                  Player player,
                                  Slot slot) {
        // Vanilla shift-click uses the same server-authoritative routing and
        // respects slot restrictions. Its hotbar overflow behavior is kept
        // for the swipe gesture, exactly like manual Shift+clicks.
        client.gameMode.handleContainerInput(
                menu.containerId, slot.index, 0, ContainerInput.QUICK_MOVE, player);
    }
}
