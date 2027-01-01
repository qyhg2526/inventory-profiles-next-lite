package dev.inventorysort.client;

import dev.inventorysort.InventorySortMod;
import dev.inventorysort.core.SortMode;
import dev.inventorysort.core.SortStyle;
import dev.inventorysort.mixin.ContainerScreenAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;

import java.util.ArrayList;
import java.util.List;

/**
 * IPN-compatible inventory buttons. The 10x10 sprites come directly from
 * Inventory Profiles Next's gui_buttons.png atlas (see NOTICE); the atlas
 * coordinates below are the ones IPN 26.4 uses for each button and its blue
 * hover state 10 px below.
 *
 * <p>Order and placement follow IPN: player-side left-to-right Sort, Columns,
 * Rows. On a storage screen both sides are shown (IPN's
 * SHOW_BUTTONS_BOTH_SIDES behaviour): the container sort group plus
 * Move-to-Player on the top row, and the player-inventory sort group plus
 * Move-to-Container on the bottom row. The player group only sorts the
 * player's 27 main slots.</p>
 */
public final class SortButtons {
    private static final int SIZE = 10;
    private static final int STEP = 12;
    private static final int ATLAS_SIZE = 256;
    private static final Identifier IPN_ATLAS = Identifier.fromNamespaceAndPath(
            InventorySortMod.MOD_ID, "textures/gui/gui_buttons.png");

    private SortButtons() {
    }

    private enum Action {
        MOVE_TO_CONTAINER("move_to_container", 50, false),
        MOVE_TO_PLAYER("move_to_player", 60, false),
        REGULAR("sort", 10, true),
        COLUMNS("columns", 20, true),
        ROWS("rows", 30, true);

        final String textureName;
        final int atlasU;
        final boolean sort;

        Action(String textureName, int atlasU, boolean sort) {
            this.textureName = textureName;
            this.atlasU = atlasU;
            this.sort = sort;
        }

        SortStyle sortStyle() {
            return switch (this) {
                case ROWS -> SortStyle.ROWS;
                case COLUMNS -> SortStyle.COLUMNS;
                case REGULAR -> SortStyle.REGULAR;
                default -> throw new IllegalStateException("not a sort action: " + this);
            };
        }
    }

    private record Placed(Action action, boolean playerSide, int x, int y) {
    }

    record ModifierKeys(boolean shift, boolean alt, boolean control, boolean capsLock) {
        static ModifierKeys capture(Minecraft client, MouseButtonEvent event) {
            return captureCurrent(client);
        }

        static ModifierKeys captureCurrent(Minecraft client) {
            return new ModifierKeys(
                    HotkeyManager.isModifierHeld(ModifierBinding.MOVE_ALL),
                    HotkeyManager.isModifierHeld(ModifierBinding.INCLUDE_HOTBAR),
                    HotkeyManager.isModifierHeld(ModifierBinding.MOVE_FOCUS),
                    HotkeyManager.isModifierHeld(ModifierBinding.MOVE_REFILL));
        }
    }

    private static List<Placed> layout(AbstractContainerScreen<?> screen) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return List.of();
        }
        AbstractContainerMenu menu = screen.getMenu();
        boolean creative = screen instanceof CreativeModeInventoryScreen;
        if (creative && !((CreativeModeInventoryScreen) screen).isInventoryOpen()) {
            return List.of();
        }

        boolean containerMode = !creative
                && !(menu instanceof InventoryMenu)
                && SortingService.hasContainerTarget(client.player, menu);
        boolean playerTarget = creative || SortTarget.player(client.player, menu) != null;
        if (!containerMode && !playerTarget) {
            return List.of();
        }

        ContainerScreenAccessor geometry = (ContainerScreenAccessor) screen;
        int left = geometry.inventorysort$getLeftPos();
        int top = geometry.inventorysort$getTopPos();
        int backgroundWidth = geometry.inventorysort$getImageWidth();
        int backgroundHeight = geometry.inventorysort$getImageHeight();

        List<Placed> buttons = new ArrayList<>();
        if (containerMode) {
            // IPN: right = 7; Move buttons are visible for a sortable storage
            // menu. MoveToPlayer is placed at right=7 on the top; right then
            // advances by 12, and Rows/Columns/Sort are placed in that order
            // from right to left. Result left-to-right: Sort, Columns, Rows,
            // MoveToPlayer. MoveToContainer is bottom-right at right=7,
            // bottom=85.
            int rightEdge = left + backgroundWidth - 7;
            boolean moveButtons = playerTarget;
            int sortStartX = moveButtons
                    ? rightEdge - SIZE - 3 * STEP
                    : rightEdge - SIZE - 2 * STEP;
            int sortY = top + 5;
            buttons.add(new Placed(Action.REGULAR, false, sortStartX, sortY));
            buttons.add(new Placed(Action.COLUMNS, false, sortStartX + STEP, sortY));
            buttons.add(new Placed(Action.ROWS, false, sortStartX + 2 * STEP, sortY));
            if (moveButtons) {
                int lowerY = top + backgroundHeight - 85 - SIZE;
                buttons.add(new Placed(Action.MOVE_TO_PLAYER, false, rightEdge - SIZE, sortY));
                // IPN's SHOW_BUTTONS_BOTH_SIDES layout: after the single
                // top-row Move-to-Player button, the player-side sort group
                // starts at right=19 and ends at right=43, immediately left
                // of Move-to-Container at right=7.
                buttons.add(new Placed(Action.REGULAR, true, sortStartX, lowerY));
                buttons.add(new Placed(Action.COLUMNS, true, sortStartX + STEP, lowerY));
                buttons.add(new Placed(Action.ROWS, true, sortStartX + 2 * STEP, lowerY));
                buttons.add(new Placed(Action.MOVE_TO_CONTAINER, false, rightEdge - SIZE, lowerY));
            }
        } else {
            // IPN: right = 7 (+18 for the extra creative-inventory tab column);
            // Rows, Columns, Sort are placed in that order from right to left.
            // Result left-to-right: Sort, Columns, Rows.
            int shift = creative ? 18 : 0;
            int rightEdge = left + backgroundWidth - 7 - shift;
            int sortStartX = rightEdge - SIZE - 2 * STEP;
            int sortY = top + backgroundHeight - 85 - SIZE;
            buttons.add(new Placed(Action.REGULAR, true, sortStartX, sortY));
            buttons.add(new Placed(Action.COLUMNS, true, sortStartX + STEP, sortY));
            buttons.add(new Placed(Action.ROWS, true, sortStartX + 2 * STEP, sortY));
        }

        List<Placed> clamped = new ArrayList<>(buttons.size());
        for (Placed button : buttons) {
            int x = Math.max(0, Math.min(button.x(), Math.max(0, screen.width - SIZE)));
            int y = Math.max(0, Math.min(button.y(), Math.max(0, screen.height - SIZE)));
            clamped.add(new Placed(button.action(), button.playerSide(), x, y));
        }
        return clamped;
    }

    public static void render(GuiGraphicsExtractor graphics, AbstractContainerScreen<?> screen,
                              int mouseX, int mouseY) {
        List<Placed> buttons = layout(screen);
        if (buttons.isEmpty()) {
            return;
        }
        Placed hovered = null;
        for (Placed button : buttons) {
            boolean hover = isInside(button, mouseX, mouseY);
            // Original IPN atlas: 10x10 cell, hover is the blue cell 10 px lower.
            graphics.blit(RenderPipelines.GUI_TEXTURED, IPN_ATLAS, button.x(), button.y(),
                    (float) button.action().atlasU, hover ? 10.0F : 0.0F,
                    SIZE, SIZE, ATLAS_SIZE, ATLAS_SIZE);
            if (hover) {
                hovered = button;
            }
        }
        if (hovered != null) {
            graphics.setComponentTooltipForNextFrame(screen.getFont(), tooltip(hovered.action()), mouseX, mouseY);
        }
    }

    public static boolean mouseClicked(AbstractContainerScreen<?> screen, MouseButtonEvent event) {
        List<Placed> buttons = layout(screen);
        // Both standard mouse buttons stay accepted for accessibility, even
        // though upstream IPN itself only handles the left button.
        // 26.2 still uses GLFW numbering: 0 = left, 1 = right.
        if (event.button() != 0 && event.button() != 1) {
            return false;
        }
        for (Placed button : buttons) {
            if (!isInside(button, event.x(), event.y())) {
                continue;
            }
            Minecraft client = Minecraft.getInstance();
            // IPN plays the vanilla button click on a successful press.
            client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            if (button.action().sort) {
                SortingService.sort(client, screen, button.action().sortStyle(), button.playerSide());
            } else {
                TransferService.moveAll(client, screen, button.action() == Action.MOVE_TO_CONTAINER,
                        event.x(), event.y(), ModifierKeys.capture(client, event));
            }
            return true;
        }
        return false;
    }

    public static boolean mouseScrolled(AbstractContainerScreen<?> screen,
                                        double mouseX,
                                        double mouseY,
                                        double verticalAmount) {
        if (verticalAmount == 0.0) {
            return false;
        }
        List<Placed> buttons = layout(screen);
        for (Placed button : buttons) {
            if (isInside(button, mouseX, mouseY)) {
                if (button.action() == Action.REGULAR) {
                    // IPN defaults: wheel down -> next, wheel up -> previous.
                    SortConfig.cycle(verticalAmount < 0.0 ? 1 : -1);
                }
                return true;
            }
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || screen instanceof CreativeModeInventoryScreen) {
            return false;
        }
        if (!SortingService.hasContainerTarget(client.player, screen.getMenu())) {
            return false;
        }
        return TransferService.scrollTransfer(client, screen, mouseX, mouseY, verticalAmount);
    }

    private static boolean isInside(Placed button, double mouseX, double mouseY) {
        return mouseX >= button.x() && mouseX < button.x() + SIZE
                && mouseY >= button.y() && mouseY < button.y() + SIZE;
    }

    /**
     * Whether a pointer position lies in the player-inventory side of a
     * container screen (the red-box label/control row and everything below
     * it, including the main inventory and hotbar). Used by the R sort
     * hotkey so sorting follows the side under the mouse.
     */
    static boolean isPlayerSideArea(AbstractContainerScreen<?> screen, double mouseX, double mouseY) {
        int playerRowY = Integer.MAX_VALUE;
        for (Placed button : layout(screen)) {
            if (button.playerSide()) {
                playerRowY = Math.min(playerRowY, button.y());
            }
        }
        if (playerRowY == Integer.MAX_VALUE) {
            return false;
        }
        ContainerScreenAccessor geometry = (ContainerScreenAccessor) screen;
        int left = geometry.inventorysort$getLeftPos();
        int top = geometry.inventorysort$getTopPos();
        return mouseX >= left && mouseX < left + geometry.inventorysort$getImageWidth()
                && mouseY >= playerRowY && mouseY < top + geometry.inventorysort$getImageHeight();
    }

    private static Component key(String name) {
        return Component.literal(name).withStyle(ChatFormatting.ITALIC);
    }

    private static List<Component> tooltip(Action action) {
        if (action == Action.REGULAR) {
            SortMode mode = SortConfig.mode();
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("inventorysort.tooltip.sort").withStyle(ChatFormatting.WHITE));
            lines.add(Component.translatable("inventorysort.tooltip.current_order",
                    Component.translatable(mode.translationKey()).withStyle(ChatFormatting.ITALIC))
                    .withStyle(ChatFormatting.DARK_PURPLE));
            lines.add(Component.translatable("inventorysort.tooltip.scroll_help.1").withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("inventorysort.tooltip.scroll_help.2").withStyle(ChatFormatting.GOLD));
            return lines;
        }
        if (!action.sort) {
            // Same content as IPN's Move button tooltip under its defaults:
            // ALWAYS_MOVE_ALL=false, ALWAYS_INCLUDE_HOTBAR=false, with the
            // four default modifier keys ALT / SHIFT / CTRL / CAPS LOCK.
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("inventorysort.tooltip.move_title_matching")
                    .withStyle(ChatFormatting.WHITE));
            lines.add(Component.translatable("inventorysort.tooltip.hold", key("ALT")).withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("inventorysort.tooltip.move_include_hotbar").withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("inventorysort.tooltip.hold", key("SHIFT")).withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("inventorysort.tooltip.move_move_matching_only").withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("inventorysort.tooltip.hold", key("CTRL")).withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("inventorysort.tooltip.move_focused_only.1").withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("inventorysort.tooltip.move_focused_only.2").withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("inventorysort.tooltip.move_focused_only.3").withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("inventorysort.tooltip.hold", key("CAPS LOCK")).withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("inventorysort.tooltip.move_just_refill.1").withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("inventorysort.tooltip.move_just_refill.2").withStyle(ChatFormatting.GOLD));
            return lines;
        }
        String key = action == Action.COLUMNS
                ? "inventorysort.tooltip.sort_columns"
                : "inventorysort.tooltip.sort_rows";
        return List.of(Component.translatable(key).withStyle(ChatFormatting.WHITE));
    }
}
