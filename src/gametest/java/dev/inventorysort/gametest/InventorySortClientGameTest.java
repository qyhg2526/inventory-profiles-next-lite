package dev.inventorysort.gametest;

import dev.inventorysort.client.SortConfig;
import com.mojang.blaze3d.platform.InputConstants;
import dev.inventorysort.core.SortMode;
import dev.inventorysort.mixin.ContainerScreenAccessor;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.GameType;

import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * End-to-end check of the real 26.4.1 client: a flat singleplayer world is
 * created, the inventory is filled by the integrated server, the inventory
 * key opens the real InventoryScreen, and mouse-wheel/mouse-button input is
 * fed through Minecraft's normal input pipeline. Clicks therefore go through
 * the same AbstractContainerScreen mixin and server-authoritative menu paths
 * as a player's clicks, and the final stacks are read back from the client.
 * A real 9x3 chest screen is also opened through the integrated server to
 * verify that container sorting targets the chest and leaves the player's
 * inventory untouched.
 *
 * <p>This lives in the separate gametest source set and is never part of the
 * released mod jar.</p>
 */
public final class InventorySortClientGameTest implements FabricClientGameTest {
    // IPN's default order from left to right: Sort, Columns, Rows.
    private static final int REGULAR_BUTTON = 0;
    private static final int COLUMNS_BUTTON = 1;
    private static final int ROWS_BUTTON = 2;

    @Override
    public void runTest(ClientGameTestContext context) {
        resetModeToDefault();
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            context.waitFor(client -> client.player != null && client.level != null);
            context.waitTicks(5);

            TestInput input = context.getInput();
            input.pressKey(options -> options.keyInventory);
            context.waitForScreen(InventoryScreen.class);
            context.waitTicks(3);

            // Hover the regular Sort button, then one wheel-down notch must
            // select the next rule and show it in the tooltip.
            moveToButton(context, REGULAR_BUTTON);
            SortMode beforeScroll = SortConfig.mode();
            if (beforeScroll != SortMode.DEFAULT) {
                throw new AssertionError("fresh test config should start on DEFAULT, got " + beforeScroll);
            }
            input.scroll(-1.0);
            context.waitTick();
            assertEquals(SortMode.ITEM_NAME, SortConfig.mode(), "wheel-down should advance one sort rule");
            context.waitTicks(2);
            Path tooltipScreenshot = context.takeScreenshot("inventory-sort-tooltip");
            System.out.println("InventorySort gametest tooltip screenshot: " + tooltipScreenshot.toAbsolutePath());

            // ---- Regular "Sort" button, item-name rule, left-click ---------
            installFixture(context, singleplayer);
            // Minecraft 26.4.1 uses 1=left, 2=middle, 3=right for MouseButtonInfo.
            input.pressMouse(1);
            context.waitTicks(8);
            assertMainLayout(context,
                    0, Items.DIAMOND, 40,
                    1, Items.DIRT, 64,
                    2, Items.DIRT, 1,
                    3, Items.STONE, 64,
                    4, Items.STONE, 5);
            assertHotbarMarker(context);
            // Let the "advancement made" toasts disappear and move the
            // cursor away, producing a clean screenshot of the result.
            context.waitTicks(140);
            moveCursorToScreenPoint(context, 4, 4);
            context.waitTicks(2);
            Path sortedScreenshot = context.takeScreenshot("inventory-sort-after-regular");
            System.out.println("InventorySort gametest sorted screenshot: " + sortedScreenshot.toAbsolutePath());

            // ---- "Sort in columns" button ---------------------------------
            installFixture(context, singleplayer);
            moveToButton(context, COLUMNS_BUTTON);
            // Exercise the secondary (right) mouse button here.
            input.pressMouse(3);
            context.waitTicks(8);
            // Three item types in a 9x3 grid become three vertical groups:
            // diamond in column 0, dirt in column 1, stone in column 2.
            assertMainLayout(context,
                    0, Items.DIAMOND, 40,
                    1, Items.DIRT, 64,
                    2, Items.STONE, 64,
                    10, Items.DIRT, 1,
                    11, Items.STONE, 5);
            assertHotbarMarker(context);

            // ---- "Sort in rows" button ------------------------------------
            installFixture(context, singleplayer);
            moveToButton(context, ROWS_BUTTON);
            input.pressMouse(1);
            context.waitTicks(8);
            // With one band, each item type is confined to its own row.
            assertMainLayout(context,
                    0, Items.DIAMOND, 40,
                    9, Items.DIRT, 64,
                    10, Items.DIRT, 1,
                    18, Items.STONE, 64,
                    19, Items.STONE, 5);
            assertHotbarMarker(context);

            // ---- Wheel through the remaining rules to count-descending ---
            // We are on ITEM_NAME. ITEM_ID -> RAW_ID -> COUNT_DESCENDING.
            moveToButton(context, REGULAR_BUTTON);
            input.scroll(-1.0);
            context.waitTick();
            assertEquals(SortMode.ITEM_ID, SortConfig.mode(), "second wheel-down should select ITEM_ID");
            input.scroll(-1.0);
            context.waitTick();
            assertEquals(SortMode.RAW_ID, SortConfig.mode(), "third wheel-down should select RAW_ID");
            input.scroll(-1.0);
            context.waitTick();
            assertEquals(SortMode.ACCUMULATED_COUNT_DESCENDING, SortConfig.mode(),
                    "fourth wheel-down should select accumulated count descending");

            installFixture(context, singleplayer);
            moveToButton(context, REGULAR_BUTTON);
            input.pressMouse(1);
            context.waitTicks(8);
            // Stone has 69, dirt 65, diamond 40 items. Full stacks come first.
            assertMainLayout(context,
                    0, Items.STONE, 64,
                    1, Items.STONE, 5,
                    2, Items.DIRT, 64,
                    3, Items.DIRT, 1,
                    4, Items.DIAMOND, 40);
            assertHotbarMarker(context);

            // Close the real screen through the same inventory key.
            input.pressKey(options -> options.keyInventory);
            context.waitFor(client -> client.gui.screen() == null);
            context.waitTicks(3);

            // ---- A real server-opened 9x3 storage container --------------
            // Open through the integrated server so the normal Open Screen
            // packet makes the client construct a real ContainerScreen. The
            // single button set must target the chest and leave every
            // player-inventory stack untouched.
            setMode(SortMode.ITEM_NAME);
            installFixture(context, singleplayer);
            openTestChest(singleplayer);
            context.waitForScreen(ContainerScreen.class);
            context.waitTicks(6);
            moveCursorToScreenPoint(context, 4, 4);
            context.waitTicks(2);
            Path chestButtonsScreenshot = context.takeScreenshot("inventory-sort-chest-buttons");
            System.out.println("InventorySort gametest chest buttons screenshot: "
                    + chestButtonsScreenshot.toAbsolutePath());

            // ---- Player-side sort group inside a storage screen (red box) --
            // IPN's SHOW_BUTTONS_BOTH_SIDES layout: the lower row's three
            // player-side buttons sort only the player's 27 main slots and
            // leave the chest untouched.
            moveToPlayerSideSortButton(context, REGULAR_BUTTON);
            input.pressMouse(1);
            context.waitTicks(10);
            assertMainLayout(context,
                    0, Items.DIAMOND, 40,
                    1, Items.DIRT, 64,
                    2, Items.DIRT, 1,
                    3, Items.STONE, 64,
                    4, Items.STONE, 5);
            assertContainerLayout(context,
                    0, Items.DIAMOND, 10,
                    1, Items.STONE, 5,
                    2, Items.DIAMOND, 30,
                    4, Items.DIRT, 64,
                    5, Items.STONE, 64,
                    7, Items.DIRT, 1);
            assertHotbarMarker(context);
            assertCursorEmpty(context);
            // Restore the player-side fixture; the container is already unsorted.
            installFixture(context, singleplayer);

            moveToContainerButton(context, REGULAR_BUTTON);
            context.waitTicks(2);
            Path chestScreenshot = context.takeScreenshot("inventory-sort-chest-tooltip");
            System.out.println("InventorySort gametest chest screenshot: " + chestScreenshot.toAbsolutePath());
            input.pressMouse(1);
            context.waitTicks(10);
            assertContainerLayout(context,
                    0, Items.DIAMOND, 40,
                    1, Items.DIRT, 64,
                    2, Items.DIRT, 1,
                    3, Items.STONE, 64,
                    4, Items.STONE, 5);
            assertMainLayout(context,
                    0, Items.DIAMOND, 10,
                    1, Items.STONE, 5,
                    2, Items.DIAMOND, 30,
                    4, Items.DIRT, 64,
                    5, Items.STONE, 64,
                    7, Items.DIRT, 1);
            assertHotbarMarker(context);

            // ---- Move button: default is IPN Move Matching ---------------
            // The chest still holds the sorted fixture (diamond/dirt/stone).
            // Add an emerald stack, a type the chest does not contain: the
            // default button press must leave it behind while moving all
            // matching types (with the same merging as IPN's move tracker).
            installFixture(context, singleplayer);
            setPlayerItem(context, singleplayer, 17, Items.EMERALD, 3);
            moveToMoveToContainerButton(context);
            context.waitTicks(2);
            Path moveTooltipScreenshot = context.takeScreenshot("inventory-sort-move-tooltip");
            System.out.println("InventorySort gametest move tooltip screenshot: "
                    + moveTooltipScreenshot.toAbsolutePath());
            input.pressMouse(1);
            context.waitTicks(20);
            assertMainLayout(context, 8, Items.EMERALD, 3);
            assertContainerLayout(context,
                    0, Items.DIAMOND, 64,
                    1, Items.DIRT, 64,
                    2, Items.DIRT, 64,
                    3, Items.STONE, 64,
                    4, Items.STONE, 64,
                    5, Items.DIAMOND, 16,
                    6, Items.DIRT, 2,
                    7, Items.STONE, 10);
            assertHotbarMarker(context);
            assertCursorEmpty(context);

            // ---- Empty destination: Matching does nothing; Shift moves all
            installFixture(context, singleplayer);
            setPlayerItem(context, singleplayer, 17, Items.EMERALD, 3);
            installChestItems(context, singleplayer);
            input.pressMouse(1);
            context.waitTicks(8);
            assertMainLayout(context,
                    0, Items.DIAMOND, 10,
                    1, Items.STONE, 5,
                    2, Items.DIAMOND, 30,
                    4, Items.DIRT, 64,
                    5, Items.STONE, 64,
                    7, Items.DIRT, 1,
                    8, Items.EMERALD, 3);
            assertContainerLayout(context);
            clickMoveButtonHolding(context, input, true, InputConstants.KEY_LSHIFT);
            assertMainLayout(context);
            assertContainerLayout(context,
                    0, Items.DIAMOND, 40,
                    1, Items.STONE, 64,
                    2, Items.DIRT, 64,
                    3, Items.STONE, 5,
                    4, Items.DIRT, 1,
                    5, Items.EMERALD, 3);
            assertHotbarMarker(context);
            assertCursorEmpty(context);

            // ---- Shift+Alt includes the hotbar in Move All ---------------
            installFixture(context, singleplayer);
            installChestItems(context, singleplayer);
            clickMoveButtonHolding(context, input, true,
                    InputConstants.KEY_LSHIFT, InputConstants.KEY_LALT);
            assertMainLayout(context);
            assertContainerLayout(context,
                    0, Items.DIAMOND, 40,
                    1, Items.STONE, 64,
                    2, Items.DIRT, 64,
                    3, Items.STONE, 5,
                    4, Items.DIRT, 1,
                    5, Items.GOLD_INGOT, 7);
            assertInventoryItem(context, 0, null, 0);
            assertCursorEmpty(context);

            // ---- Cursor-held Focus Move: only that item type moves --------
            installFixture(context, singleplayer);
            setPlayerItem(context, singleplayer, 17, Items.EMERALD, 10);
            setPlayerItem(context, singleplayer, 18, Items.EMERALD, 5);
            installChestItems(context, singleplayer);
            // Main index 9 is chest-menu slot 27 + 9 = 36. Left-click picks
            // up emerald x5, then clicking Move with the stack on the cursor
            // uses Focus Match: clear cursor into the partial emerald stack
            // (10 -> 15), then move that focused type to the empty chest.
            moveToSlotCenter(context, 36);
            input.pressMouse(1);
            context.waitTicks(3);
            assertCursorItem(context, Items.EMERALD, 5);
            moveToMoveToContainerButton(context);
            input.pressMouse(1);
            context.waitTicks(20);
            assertMainLayout(context,
                    0, Items.DIAMOND, 10,
                    1, Items.STONE, 5,
                    2, Items.DIAMOND, 30,
                    4, Items.DIRT, 64,
                    5, Items.STONE, 64,
                    7, Items.DIRT, 1);
            assertContainerLayout(context, 0, Items.EMERALD, 15);
            assertHotbarMarker(context);
            assertCursorEmpty(context);

            // ---- Move toward the player: Matching moves only chest types --
            // The main inventory contains diamonds, stone and dirt, but no
            // emeralds. The top-right Move button takes diamonds out of the
            // chest into the partial main stack and leaves emeralds behind.
            installFixture(context, singleplayer);
            installChestItems(context, singleplayer,
                    0, Items.DIAMOND, 10,
                    1, Items.EMERALD, 10);
            moveToMoveToPlayerButton(context);
            input.pressMouse(1);
            context.waitTicks(20);
            assertContainerLayout(context, 1, Items.EMERALD, 10);
            assertMainLayout(context,
                    0, Items.DIAMOND, 20,
                    1, Items.STONE, 5,
                    2, Items.DIAMOND, 30,
                    4, Items.DIRT, 64,
                    5, Items.STONE, 64,
                    7, Items.DIRT, 1);
            assertHotbarMarker(context);
            assertCursorEmpty(context);

            // ---- Caps Lock REFILL: only top up existing partial stacks ---
            installFixture(context, singleplayer);
            installChestItems(context, singleplayer,
                    0, Items.EMERALD, 10,
                    1, Items.DIRT, 60,
                    2, Items.DIRT, 64,
                    3, Items.STONE, 63,
                    4, Items.DIAMOND, 64,
                    5, Items.STONE, 10);
            clickMoveButtonHolding(context, input, true, InputConstants.KEY_CAPSLOCK);
            assertContainerLayout(context,
                    0, Items.EMERALD, 10,
                    1, Items.DIRT, 64,
                    2, Items.DIRT, 64,
                    3, Items.STONE, 64,
                    4, Items.DIAMOND, 64,
                    5, Items.STONE, 64);
            // D10, D30 and dirt1 have no partial destination so stay. Stone5
            // topped up stone63 (+1) and stone10 (+4). Dirt64 filled dirt60
            // by 4 and returned 60; stone64 filled stone14 by 50 and returned 14.
            assertMainLayout(context,
                    0, Items.DIAMOND, 10,
                    2, Items.DIAMOND, 30,
                    4, Items.DIRT, 60,
                    5, Items.STONE, 14,
                    7, Items.DIRT, 1);
            assertHotbarMarker(context);
            assertCursorEmpty(context);

            // ---- Mouse-wheel default: exactly one item each notch --------
            installFixture(context, singleplayer);
            installChestItems(context, singleplayer, 0, Items.DIAMOND, 10);
            moveToSlotCenter(context, 27); // main index 0
            input.scroll(1.0);
            context.waitTicks(4);
            assertMainLayout(context,
                    0, Items.DIAMOND, 9,
                    1, Items.STONE, 5,
                    2, Items.DIAMOND, 30,
                    4, Items.DIRT, 64,
                    5, Items.STONE, 64,
                    7, Items.DIRT, 1);
            assertContainerLayout(context, 0, Items.DIAMOND, 11);
            input.scroll(1.0);
            context.waitTicks(4);
            assertMainLayout(context,
                    0, Items.DIAMOND, 8,
                    1, Items.STONE, 5,
                    2, Items.DIAMOND, 30,
                    4, Items.DIRT, 64,
                    5, Items.STONE, 64,
                    7, Items.DIRT, 1);
            assertContainerLayout(context, 0, Items.DIAMOND, 12);

            moveToSlotCenter(context, 0);
            input.scroll(-1.0);
            context.waitTicks(4);
            assertMainLayout(context,
                    0, Items.DIAMOND, 9,
                    1, Items.STONE, 5,
                    2, Items.DIAMOND, 30,
                    4, Items.DIRT, 64,
                    5, Items.STONE, 64,
                    7, Items.DIRT, 1);
            assertContainerLayout(context, 0, Items.DIAMOND, 11);
            input.scroll(-1.0);
            context.waitTicks(4);
            assertContainerLayout(context, 0, Items.DIAMOND, 10);
            assertMainLayout(context,
                    0, Items.DIAMOND, 10,
                    1, Items.STONE, 5,
                    2, Items.DIAMOND, 30,
                    4, Items.DIRT, 64,
                    5, Items.STONE, 64,
                    7, Items.DIRT, 1);
            assertCursorEmpty(context);

            // ---- Shift+wheel moves the whole hovered stack into one slot --
            installFixture(context, singleplayer);
            installChestItems(context, singleplayer, 0, Items.DIRT, 32);
            moveToSlotCenter(context, 31); // main index 4 = dirt x64
            scrollHolding(context, input, InputConstants.KEY_LSHIFT, 1.0);
            context.waitTicks(8);
            // Fits 32 into the partial chest stack; remaining 32 returns to
            // its source, and no additional empty slot is used.
            assertMainLayout(context,
                    0, Items.DIAMOND, 10,
                    1, Items.STONE, 5,
                    2, Items.DIAMOND, 30,
                    4, Items.DIRT, 32,
                    5, Items.STONE, 64,
                    7, Items.DIRT, 1);
            assertContainerLayout(context, 0, Items.DIRT, 64);
            scrollHolding(context, input, InputConstants.KEY_LSHIFT, 1.0);
            context.waitTicks(8);
            // The partial target is full now, so the whole remainder goes to
            // the first empty destination slot.
            assertMainLayout(context,
                    0, Items.DIAMOND, 10,
                    1, Items.STONE, 5,
                    2, Items.DIAMOND, 30,
                    5, Items.STONE, 64,
                    7, Items.DIRT, 1);
            assertContainerLayout(context, 0, Items.DIRT, 64, 1, Items.DIRT, 32);
            assertHotbarMarker(context);
            assertCursorEmpty(context);

            // ---- Shift + left-drag swipe quick transfer -------------------
            installFixture(context, singleplayer);
            installChestItems(context, singleplayer);
            swipeAcrossMainSlots(context, 27, 35);
            assertMainLayout(context);
            assertContainerLayout(context,
                    0, Items.DIAMOND, 40,
                    1, Items.STONE, 64,
                    2, Items.DIRT, 64,
                    3, Items.STONE, 5,
                    4, Items.DIRT, 1);
            assertHotbarMarker(context);
            assertCursorEmpty(context);

            context.runOnClient(client -> client.player.closeContainer());
            context.waitFor(client -> client.gui.screen() == null);
            context.waitTicks(3);

            // ---- Sorting on a non-storage screen -------------------------
            // The crafting table has no rectangular storage area; its sort
            // buttons cover the player's main inventory. The same player-side
            // branch serves furnaces, anvils, enchanting and trading screens.
            setMode(SortMode.ITEM_NAME);
            installFixture(context, singleplayer);
            openCraftingTable(singleplayer);
            context.waitForScreen(CraftingScreen.class);
            context.waitTicks(6);
            Path craftingScreenshot = context.takeScreenshot("inventory-sort-crafting-table");
            System.out.println("InventorySort gametest crafting screenshot: " + craftingScreenshot.toAbsolutePath());
            moveToButton(context, REGULAR_BUTTON);
            input.pressMouse(1);
            context.waitTicks(10);
            assertMainLayout(context,
                    0, Items.DIAMOND, 40,
                    1, Items.DIRT, 64,
                    2, Items.DIRT, 1,
                    3, Items.STONE, 64,
                    4, Items.STONE, 5);
            assertHotbarMarker(context);
            assertCursorEmpty(context);
            context.runOnClient(client -> client.player.closeContainer());
            context.waitFor(client -> client.gui.screen() == null);
            context.waitTicks(3);

            // ---- Creative inventory's survival-inventory tab -------------
            // IPN shows its player-side sort buttons on this tab and sorts
            // the player's real InventoryMenu (the Creative ItemPickerMenu is
            // only a client-side item grid with different slot ids). Verify
            // that clicking our button really sorts the player's 27 slots.
            singleplayer.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.setGameMode(GameType.CREATIVE);
            });
            context.waitTicks(5);
            setMode(SortMode.ITEM_NAME);
            installFixture(context, singleplayer);
            input.pressKey(options -> options.keyInventory);
            context.waitForScreen(CreativeModeInventoryScreen.class);
            context.waitTicks(4);
            selectCreativeInventoryTab(context);
            context.waitTicks(3);
            Path creativeScreenshot = context.takeScreenshot("inventory-sort-creative-inventory-tab");
            System.out.println("InventorySort gametest creative screenshot: " + creativeScreenshot.toAbsolutePath());
            moveToCreativeButton(context, REGULAR_BUTTON);
            input.pressMouse(1);
            context.waitTicks(10);
            assertMainLayout(context,
                    0, Items.DIAMOND, 40,
                    1, Items.DIRT, 64,
                    2, Items.DIRT, 1,
                    3, Items.STONE, 64,
                    4, Items.STONE, 5);
            assertHotbarMarker(context);
            context.runOnClient(client -> client.player.closeContainer());
            context.waitFor(client -> client.gui.screen() == null);
            context.waitTicks(3);
        } finally {
            resetModeToDefault();
        }
    }

    private static void installFixture(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
        singleplayer.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            Inventory inventory = player.getInventory();
            inventory.clearContent();
            // Marker in the hotbar: sorting must never touch the hotbar.
            inventory.setItem(0, new ItemStack(Items.GOLD_INGOT, 7));
            // Main inventory indices 9..35, deliberately unsorted and split.
            inventory.setItem(9, new ItemStack(Items.DIAMOND, 10));
            inventory.setItem(10, new ItemStack(Items.STONE, 5));
            inventory.setItem(11, new ItemStack(Items.DIAMOND, 30));
            inventory.setItem(13, new ItemStack(Items.DIRT, 64));
            inventory.setItem(14, new ItemStack(Items.STONE, 64));
            inventory.setItem(16, new ItemStack(Items.DIRT, 1));
            player.inventoryMenu.broadcastChanges();
        });
        context.waitTicks(5);
    }

    /** Sets one player Inventory index (0..8 hotbar, 9..35 main, 40 off-hand). */
    private static void setPlayerItem(ClientGameTestContext context,
                                      TestSingleplayerContext singleplayer,
                                      int inventoryIndex,
                                      Item item,
                                      int count) {
        singleplayer.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.getInventory().setItem(inventoryIndex, new ItemStack(item, count));
            player.containerMenu.broadcastChanges();
        });
        context.waitTicks(5);
    }

    /**
     * Clears the open chest and fills the listed (chest slot, item, count)
     * triples. The chest is the integrated server's real ChestMenu container,
     * so the normal state-sync packet refreshes the client view.
     */
    private static void installChestItems(ClientGameTestContext context,
                                          TestSingleplayerContext singleplayer,
                                          Object... triples) {
        if (triples.length % 3 != 0) {
            throw new IllegalArgumentException("expected (slot, item, count) triples");
        }
        singleplayer.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            if (!(player.containerMenu instanceof ChestMenu chestMenu)) {
                throw new AssertionError("expected an open ChestMenu, got " + player.containerMenu);
            }
            chestMenu.getContainer().clearContent();
            for (int i = 0; i < triples.length; i += 3) {
                int slot = (Integer) triples[i];
                Item item = (Item) triples[i + 1];
                int count = (Integer) triples[i + 2];
                chestMenu.getContainer().setItem(slot, new ItemStack(item, count));
            }
            chestMenu.broadcastChanges();
        });
        context.waitTicks(6);
    }

    /**
     * Moves the physical-logical cursor to one of the three player-side sort
     * buttons (ordinary inventory, crafting table, ...). index 0 = regular
     * sort (left-most), 1 = columns, 2 = rows (right-most), like IPN.
     */
    private static void moveToButton(ClientGameTestContext context, int index) {
        double[] center = context.computeOnClient(client -> {
            Screen screen = client.gui.screen();
            if (!(screen instanceof AbstractContainerScreen<?> containerScreen)
                    || screen instanceof CreativeModeInventoryScreen) {
                throw new AssertionError("expected a player-side container screen, got " + screen);
            }
            ContainerScreenAccessor geometry = (ContainerScreenAccessor) containerScreen;
            return new double[]{
                    geometry.inventorysort$getLeftPos() + geometry.inventorysort$getImageWidth()
                            - 7 - 34 + 5 + 12 * index,
                    geometry.inventorysort$getTopPos() + geometry.inventorysort$getImageHeight()
                            - 85 - 5
            };
        });
        moveCursorToScreenPoint(context, center[0], center[1]);
    }

    /**
     * Same sort-button layout as moveToButton, but for a 9x3 chest GUI, where
     * the buttons sit 5 px below the top of the GUI. The group is 12 px left
     * of the player-side position because the "move to player" button occupies
     * the rightmost top-row spot.
     */
    private static void moveToContainerButton(ClientGameTestContext context, int index) {
        double[] center = context.computeOnClient(client -> {
            Screen screen = client.gui.screen();
            if (!(screen instanceof ContainerScreen containerScreen)) {
                throw new AssertionError("expected a ContainerScreen, got " + screen);
            }
            AbstractContainerScreen<?> abstractScreen = containerScreen;
            ContainerScreenAccessor geometry = (ContainerScreenAccessor) abstractScreen;
            return new double[]{
                    geometry.inventorysort$getLeftPos() + geometry.inventorysort$getImageWidth()
                            - 7 - 34 - 12 + 5 + 12 * index,
                    geometry.inventorysort$getTopPos() + 5 + 5
            };
        });
        moveCursorToScreenPoint(context, center[0], center[1]);
    }

    /**
     * The player-side sort group on a storage screen's lower (label) row.
     * x is the same as the container-side group; y is the button row directly
     * above the player's main inventory (the red box in the feedback image).
     */
    private static void moveToPlayerSideSortButton(ClientGameTestContext context, int index) {
        double[] center = context.computeOnClient(client -> {
            Screen screen = client.gui.screen();
            if (!(screen instanceof ContainerScreen containerScreen)) {
                throw new AssertionError("expected a ContainerScreen, got " + screen);
            }
            ContainerScreenAccessor geometry = (ContainerScreenAccessor) containerScreen;
            return new double[]{
                    geometry.inventorysort$getLeftPos() + geometry.inventorysort$getImageWidth()
                            - 7 - 34 - 12 + 5 + 12 * index,
                    geometry.inventorysort$getTopPos() + geometry.inventorysort$getImageHeight()
                            - 85 - 5
            };
        });
        moveCursorToScreenPoint(context, center[0], center[1]);
    }

    private static void moveToMoveToPlayerButton(ClientGameTestContext context) {
        moveToMoveAllButton(context, false);
    }

    private static void moveToMoveToContainerButton(ClientGameTestContext context) {
        moveToMoveAllButton(context, true);
    }

    /**
     * Holds real (Fabric-synthesised keyboard) modifier keys through the same
     * KeyboardHandler -> HotkeyManager path as a player, left-clicks the Move
     * button, then releases the keys. This also proves the configured hold
     * keys are honoured rather than hard-coded mouse-event bits.
     */
    private static void clickMoveButtonHolding(ClientGameTestContext context,
                                               TestInput input,
                                               boolean toContainer,
                                               int... keyCodes) {
        moveToMoveAllButton(context, toContainer);
        for (int key : keyCodes) {
            input.holdKey(key);
        }
        context.waitTick();
        try {
            input.pressMouse(1);
            context.waitTicks(4);
        } finally {
            for (int i = keyCodes.length - 1; i >= 0; i--) {
                input.releaseKey(keyCodes[i]);
            }
        }
        context.waitTicks(16);
    }

    private static void scrollHolding(ClientGameTestContext context,
                                      TestInput input,
                                      int modifierKey,
                                      double amount) {
        input.holdKey(modifierKey);
        context.waitTick();
        try {
            input.scroll(amount);
        } finally {
            input.releaseKey(modifierKey);
        }
        context.waitTicks(4);
    }

    /**
     * Move-all buttons on a storage screen: top-right (MOVE_TO_PLAYER) and
     * bottom-right (MOVE_TO_CONTAINER), both centered 12 px from the right
     * edge. The bottom button sits 85 px from the bottom (IPN's player-side
     * vertical anchor).
     */
    private static void moveToMoveAllButton(ClientGameTestContext context, boolean toContainer) {
        double[] center = context.computeOnClient(client -> {
            Screen screen = client.gui.screen();
            if (!(screen instanceof ContainerScreen containerScreen)) {
                throw new AssertionError("expected a ContainerScreen, got " + screen);
            }
            ContainerScreenAccessor geometry = (ContainerScreenAccessor) containerScreen;
            double centerY = toContainer
                    ? geometry.inventorysort$getTopPos() + geometry.inventorysort$getImageHeight() - 85 - 5
                    : geometry.inventorysort$getTopPos() + 5 + 5;
            return new double[]{
                    geometry.inventorysort$getLeftPos() + geometry.inventorysort$getImageWidth() - 7 - 5,
                    centerY
            };
        });
        moveCursorToScreenPoint(context, center[0], center[1]);
    }

    /** Moves the cursor to the center of a menu slot (chest slot ids or player slots 27..62). */
    private static void moveToSlotCenter(ClientGameTestContext context, int menuSlot) {
        double[] center = context.computeOnClient(client -> {
            Screen screen = client.gui.screen();
            if (!(screen instanceof AbstractContainerScreen<?> containerScreen)) {
                throw new AssertionError("expected a container screen, got " + screen);
            }
            ContainerScreenAccessor geometry = (ContainerScreenAccessor) containerScreen;
            Slot slot = containerScreen.getMenu().slots.get(menuSlot);
            return new double[]{
                    geometry.inventorysort$getLeftPos() + slot.x + 8,
                    geometry.inventorysort$getTopPos() + slot.y + 8
            };
        });
        moveCursorToScreenPoint(context, center[0], center[1]);
    }

    /**
     * Holds Shift and the left mouse button, then drags across the given
     * contiguous chest-menu slot ids. Only newly entered non-empty slots are
     * quick-moved by SwipeTransfer.
     */
    private static void swipeAcrossMainSlots(ClientGameTestContext context,
                                            int firstMenuSlot,
                                            int lastExclusive) {
        TestInput input = context.getInput();
        moveToSlotCenter(context, firstMenuSlot);
        // Hold the real left-Shift key through KeyboardHandler; the Swipe
        // detector reads the HotkeyManager pressed-key state because Fabric's
        // synthetic mouse events always have a zero modifier mask.
        input.holdKey(InputConstants.KEY_LSHIFT);
        context.waitTick();
        try {
            input.holdMouse(1);
            context.waitTick();
            for (int slot = firstMenuSlot + 1; slot < lastExclusive; slot++) {
                moveToSlotCenter(context, slot);
            }
            context.waitTicks(2);
        } finally {
            input.releaseMouse(1);
            input.releaseKey(InputConstants.KEY_LSHIFT);
        }
        context.waitTicks(10);
    }

    private static void moveCursorToScreenPoint(ClientGameTestContext context, double screenX, double screenY) {
        double[] raw = context.computeOnClient(client -> new double[]{
                // TestInput.setCursorPos feeds MouseHandler's raw window-pixel
                // position; Screen coordinates are window * guiScaled / screen.
                screenX * client.getWindow().getScreenWidth() / client.getWindow().getGuiScaledWidth(),
                screenY * client.getWindow().getScreenHeight() / client.getWindow().getGuiScaledHeight()
        });
        context.getInput().setCursorPos(raw[0], raw[1]);
        context.waitTicks(2);
    }

    /**
     * The Creative inventory shifts the three-button group 18 px to the left
     * on its survival-inventory tab, to make room for the extra tab column.
     */
    private static void moveToCreativeButton(ClientGameTestContext context, int index) {
        double[] center = context.computeOnClient(client -> {
            Screen screen = client.gui.screen();
            if (!(screen instanceof CreativeModeInventoryScreen creativeScreen)) {
                throw new AssertionError("expected a CreativeModeInventoryScreen, got " + screen);
            }
            if (!creativeScreen.isInventoryOpen()) {
                throw new AssertionError("creative survival-inventory tab should be open");
            }
            ContainerScreenAccessor geometry = (ContainerScreenAccessor) creativeScreen;
            return new double[]{
                    geometry.inventorysort$getLeftPos() + geometry.inventorysort$getImageWidth()
                            - 7 - 18 - 34 + 5 + 12 * index,
                    geometry.inventorysort$getTopPos() + geometry.inventorysort$getImageHeight()
                            - 85 - 5
            };
        });
        moveCursorToScreenPoint(context, center[0], center[1]);
    }

    /** Selects the survival-inventory tab inside the Creative inventory screen. */
    private static void selectCreativeInventoryTab(ClientGameTestContext context) {
        context.runOnClient(client -> {
            Screen screen = client.gui.screen();
            if (!(screen instanceof CreativeModeInventoryScreen creativeScreen)) {
                throw new AssertionError("expected a CreativeModeInventoryScreen, got " + screen);
            }
            if (creativeScreen.isInventoryOpen()) {
                return;
            }
            try {
                CreativeModeTab inventoryTab = CreativeModeTabs.allTabs().stream()
                        .filter(tab -> tab.getType() == CreativeModeTab.Type.INVENTORY)
                        .findFirst()
                        .orElseThrow(() -> new AssertionError("creative inventory tab not found"));
                Method selectTab = CreativeModeInventoryScreen.class
                        .getDeclaredMethod("selectTab", CreativeModeTab.class);
                selectTab.setAccessible(true);
                selectTab.invoke(creativeScreen, inventoryTab);
            } catch (ReflectiveOperationException exception) {
                throw new RuntimeException("could not select the creative survival-inventory tab", exception);
            }
        });
        context.waitTicks(2);
    }

    private static void openTestChest(TestSingleplayerContext singleplayer) {
        singleplayer.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            SimpleContainer chest = new SimpleContainer(27);
            chest.setItem(0, new ItemStack(Items.DIAMOND, 10));
            chest.setItem(1, new ItemStack(Items.STONE, 5));
            chest.setItem(2, new ItemStack(Items.DIAMOND, 30));
            chest.setItem(4, new ItemStack(Items.DIRT, 64));
            chest.setItem(5, new ItemStack(Items.STONE, 64));
            chest.setItem(7, new ItemStack(Items.DIRT, 1));
            player.openMenu(new SimpleMenuProvider(
                    (syncId, playerInventory, ignored) -> ChestMenu.threeRows(syncId, playerInventory, chest),
                    Component.literal("Inventory Sort Test Chest")));
        });
    }

    private static void openCraftingTable(TestSingleplayerContext singleplayer) {
        singleplayer.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.openMenu(new SimpleMenuProvider(
                    (syncId, playerInventory, ignored) ->
                            new CraftingMenu(syncId, playerInventory, ContainerLevelAccess.NULL),
                    Component.literal("Inventory Sort Test Crafting")));
        });
    }

    /**
     * Asserts the 27 main-inventory stacks. Arguments are triples of
     * (main-index 0..26, Item, count); every unlisted main slot must be empty.
     */
    private static void assertMainLayout(ClientGameTestContext context, Object... triples) {
        Map<Integer, ExpectedStack> expected = toExpectedMap(triples);
        context.runOnClient(client -> {
            Inventory inventory = client.player.getInventory();
            for (int mainIndex = 0; mainIndex < 27; mainIndex++) {
                int inventoryIndex = 9 + mainIndex;
                ItemStack actual = inventory.getItem(inventoryIndex);
                ExpectedStack wanted = expected.get(mainIndex);
                assertStack("main slot " + mainIndex, actual, wanted);
            }
        });
    }

    private static void assertHotbarMarker(ClientGameTestContext context) {
        context.runOnClient(client -> {
            ItemStack marker = client.player.getInventory().getItem(0);
            if (marker.getItem() != Items.GOLD_INGOT || marker.getCount() != 7) {
                throw new AssertionError("hotbar marker was changed: "
                        + marker.getCount() + "x " + marker.getItem());
            }
        });
    }

    private static void assertInventoryItem(ClientGameTestContext context,
                                            int inventoryIndex,
                                            Item item,
                                            int count) {
        context.runOnClient(client -> {
            assertStack("inventory index " + inventoryIndex,
                    client.player.getInventory().getItem(inventoryIndex),
                    item == null ? null : new ExpectedStack(item, count));
        });
    }

    private static void assertCursorItem(ClientGameTestContext context, Item item, int count) {
        context.runOnClient(client -> {
            Screen screen = client.gui.screen();
            if (!(screen instanceof AbstractContainerScreen<?> containerScreen)) {
                throw new AssertionError("expected a container screen, got " + screen);
            }
            assertStack("cursor", containerScreen.getMenu().getCarried(), new ExpectedStack(item, count));
        });
    }

    private static void assertCursorEmpty(ClientGameTestContext context) {
        context.runOnClient(client -> {
            Screen screen = client.gui.screen();
            if (screen instanceof AbstractContainerScreen<?> containerScreen) {
                ItemStack carried = containerScreen.getMenu().getCarried();
                if (!carried.isEmpty()) {
                    throw new AssertionError("cursor should be empty, but holds "
                            + carried.getCount() + "x " + carried.getItem());
                }
            }
        });
    }

    /**
     * Asserts the first 27 slots of the open ChestMenu, i.e. the chest grid
     * itself (the player inventory follows at 27..62).
     */
    private static void assertContainerLayout(ClientGameTestContext context, Object... triples) {
        Map<Integer, ExpectedStack> expected = toExpectedMap(triples);
        context.runOnClient(client -> {
            Screen screen = client.gui.screen();
            if (!(screen instanceof ContainerScreen containerScreen)) {
                throw new AssertionError("expected the chest screen, got " + screen);
            }
            AbstractContainerMenu menu = containerScreen.getMenu();
            for (int slot = 0; slot < 27; slot++) {
                assertStack("chest slot " + slot, menu.slots.get(slot).getItem(), expected.get(slot));
            }
        });
    }

    private static Map<Integer, ExpectedStack> toExpectedMap(Object... triples) {
        if (triples.length % 3 != 0) {
            throw new IllegalArgumentException("expected (index, item, count) triples");
        }
        Map<Integer, ExpectedStack> expected = new HashMap<>();
        for (int i = 0; i < triples.length; i += 3) {
            int index = (Integer) triples[i];
            Item item = (Item) triples[i + 1];
            int count = (Integer) triples[i + 2];
            if (index < 0 || index >= 27) {
                throw new IllegalArgumentException("slot index out of range: " + index);
            }
            expected.put(index, new ExpectedStack(item, count));
        }
        return expected;
    }

    private static void assertStack(String label, ItemStack actual, ExpectedStack wanted) {
        if (wanted == null) {
            if (!actual.isEmpty()) {
                throw new AssertionError(label + " should be empty, got "
                        + actual.getCount() + "x " + actual.getItem());
            }
        } else if (actual.isEmpty()
                || actual.getItem() != wanted.item()
                || actual.getCount() != wanted.count()) {
            throw new AssertionError(label + " should be "
                    + wanted.count() + "x " + wanted.item() + ", got "
                    + actual.getCount() + "x " + (actual.isEmpty() ? "empty" : actual.getItem()));
        }
    }

    private static void resetModeToDefault() {
        for (int i = 0; i < SortMode.values().length && SortConfig.mode() != SortMode.DEFAULT; i++) {
            SortConfig.cycle(-1);
        }
        if (SortConfig.mode() != SortMode.DEFAULT) {
            throw new AssertionError("could not reset sort mode to DEFAULT");
        }
    }

    private static void setMode(SortMode target) {
        for (int i = 0; i < SortMode.values().length && SortConfig.mode() != target; i++) {
            SortConfig.cycle(1);
        }
        if (SortConfig.mode() != target) {
            throw new AssertionError("could not switch sort mode to " + target);
        }
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!expected.equals(actual)) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }

    private record ExpectedStack(Item item, int count) {
    }
}
