package dev.inventorysort.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.inventorysort.client.HotkeyAction;
import dev.inventorysort.client.HotkeyManager;
import dev.inventorysort.client.HotkeySettings;
import dev.inventorysort.client.ModConfigScreen;
import dev.inventorysort.client.ModifierBinding;
import dev.inventorysort.client.SortConfig;
import dev.inventorysort.core.KeyChord;
import dev.inventorysort.core.SortMode;
import dev.inventorysort.mixin.ContainerScreenAccessor;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Real-client coverage for IPN-style hotkeys and the Mod Menu settings UI.
 * Uses the Fabric client gametest keyboard path, which reaches our
 * KeyboardHandler mixin exactly like physical key events.
 */
public final class HotkeyAndConfigClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        HotkeySettings.resetDefaults();
        setSortMode(SortMode.ITEM_NAME);
        context.runOnClient(client -> HotkeyManager.resetState());
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            context.waitFor(client -> client.player != null && client.level != null);
            context.waitTicks(5);
            TestInput input = context.getInput();

            // ---- Default R hotkey sorts the open inventory ----------------
            installFixture(context, singleplayer);
            input.pressKey(options -> options.keyInventory);
            context.waitForScreen(InventoryScreen.class);
            context.waitTicks(3);
            input.pressKey(InputConstants.KEY_R);
            context.waitTicks(10);
            assertMainLayout(context,
                    0, Items.DIAMOND, 40,
                    1, Items.DIRT, 64,
                    2, Items.DIRT, 1,
                    3, Items.STONE, 64,
                    4, Items.STONE, 5);
            assertHotbarMarker(context);
            input.pressKey(options -> options.keyInventory);
            context.waitFor(client -> client.gui.screen() == null);
            context.waitTicks(3);

            // ---- R sorts the GUI side under the mouse on a storage screen --
            installFixture(context, singleplayer);
            openTestChest(singleplayer);
            context.waitForScreen(ContainerScreen.class);
            context.waitTicks(6);
            installChestItems(context, singleplayer,
                    0, Items.STONE, 64,
                    1, Items.DIRT, 1,
                    2, Items.STONE, 5);

            // Mouse over a chest storage slot: R sorts the chest; player untouched.
            moveToSlotCenter(context, 0);
            input.pressKey(InputConstants.KEY_R);
            context.waitTicks(12);
            assertContainerLayout(context,
                    0, Items.DIRT, 1,
                    1, Items.STONE, 64,
                    2, Items.STONE, 5);
            assertMainLayout(context,
                    0, Items.DIAMOND, 10,
                    1, Items.STONE, 5,
                    2, Items.DIAMOND, 30,
                    4, Items.DIRT, 64,
                    5, Items.STONE, 64,
                    7, Items.DIRT, 1);
            assertHotbarMarker(context);

            // Mouse over the player main inventory: R sorts the player's 27
            // main slots only; the already-sorted chest stays untouched.
            moveToSlotCenter(context, 27);
            input.pressKey(InputConstants.KEY_R);
            context.waitTicks(12);
            assertMainLayout(context,
                    0, Items.DIAMOND, 40,
                    1, Items.DIRT, 64,
                    2, Items.DIRT, 1,
                    3, Items.STONE, 64,
                    4, Items.STONE, 5);
            assertContainerLayout(context,
                    0, Items.DIRT, 1,
                    1, Items.STONE, 64,
                    2, Items.STONE, 5);
            assertHotbarMarker(context);

            // Even over the red-box button row itself (no slot there), R uses
            // the player-side inventory target.
            installFixture(context, singleplayer);
            moveToPlayerSideSortButton(context, 0);
            input.pressKey(InputConstants.KEY_R);
            context.waitTicks(12);
            assertMainLayout(context,
                    0, Items.DIAMOND, 40,
                    1, Items.DIRT, 64,
                    2, Items.DIRT, 1,
                    3, Items.STONE, 64,
                    4, Items.STONE, 5);
            assertContainerLayout(context,
                    0, Items.DIRT, 1,
                    1, Items.STONE, 64,
                    2, Items.STONE, 5);
            assertHotbarMarker(context);
            context.runOnClient(client -> client.player.closeContainer());
            context.waitFor(client -> client.gui.screen() == null);
            context.waitTicks(3);

            // ---- Default R,T chord: R sorts, T moves toward hovered side --
            installFixture(context, singleplayer);
            openTestChest(singleplayer);
            context.waitForScreen(ContainerScreen.class);
            context.waitTicks(6);
            installChestItems(context, singleplayer,
                    0, Items.DIAMOND, 10,
                    1, Items.EMERALD, 10);
            moveToSlotCenter(context, 0); // hover a container storage slot -> move to player
            input.holdKey(InputConstants.KEY_R);
            context.waitTick();
            input.pressKey(InputConstants.KEY_T);
            context.waitTicks(14);
            input.releaseKey(InputConstants.KEY_R);
            context.waitTicks(4);
            assertContainerLayout(context, 1, Items.EMERALD, 10);
            assertMainLayout(context,
                    0, Items.DIAMOND, 20,
                    1, Items.STONE, 5,
                    2, Items.DIAMOND, 30,
                    4, Items.DIRT, 64,
                    5, Items.STONE, 64,
                    7, Items.DIRT, 1);
            assertHotbarMarker(context);
            context.runOnClient(client -> client.player.closeContainer());
            context.waitFor(client -> client.gui.screen() == null);
            context.waitTicks(3);
            // Let the new-world recipe/advancement toasts fade before taking
            // documentation screenshots of the settings screen.
            context.waitTicks(140);

            // ---- Open the settings screen through the real Mod Menu API ---
            context.runOnClient(client -> {
                ModMenuApi api = FabricLoader.getInstance().getEntrypointContainers("modmenu", ModMenuApi.class).stream()
                        .filter(container -> container.getProvider().getMetadata().getId().equals("inventory-profiles-next-lite"))
                        .map(container -> container.getEntrypoint())
                        .findFirst()
                        .orElseThrow(() -> new AssertionError("inventory-profiles-next-lite modmenu entrypoint was not registered"));
                client.gui.setScreen(api.getModConfigScreenFactory().create(null));
            });
            context.waitForScreen(ModConfigScreen.class);
            context.waitTicks(3);
            Path settingsScreenshot = context.takeScreenshot("inventory-settings-hotkeys-defaults");
            System.out.println("InventorySort gametest settings screenshot: " + settingsScreenshot.toAbsolutePath());

            // Click row 1 (Sort in Columns, default Unbound), then press C.
            clickBindingRow(context, input, 1);
            input.pressKey(InputConstants.KEY_C);
            context.waitTicks(3);
            assertEquals(KeyChord.of(InputConstants.KEY_C),
                    HotkeySettings.chord(HotkeyAction.SORT_IN_COLUMNS),
                    "config UI should bind Sort in Columns to C");
            // Also capture a real two-key chord through the UI: J + K for
            // Sort in Rows. Release the final key to finish capture.
            context.waitTicks(2);
            clickBindingRow(context, input, 2);
            input.holdKey(InputConstants.KEY_J);
            input.pressKey(InputConstants.KEY_K);
            input.releaseKey(InputConstants.KEY_J);
            context.waitTicks(3);
            assertEquals(KeyChord.of(InputConstants.KEY_J, InputConstants.KEY_K),
                    HotkeySettings.chord(HotkeyAction.SORT_IN_ROWS),
                    "config UI should capture J + K as one simultaneous chord");
            assertTrue(Files.isRegularFile(HotkeySettings.configPath()), "hotkey config file should exist");
            HotkeySettings.reload();
            assertEquals(KeyChord.of(InputConstants.KEY_C),
                    HotkeySettings.chord(HotkeyAction.SORT_IN_COLUMNS),
                    "rebound C must survive a fresh reload from disk");
            assertEquals(KeyChord.of(InputConstants.KEY_J, InputConstants.KEY_K),
                    HotkeySettings.chord(HotkeyAction.SORT_IN_ROWS),
                    "captured chord must survive a fresh reload from disk");
            moveCursorToScreenPoint(context, 4, 4);
            context.waitTicks(3);
            Path reboundScreenshot = context.takeScreenshot("inventory-settings-hotkeys-rebound");
            System.out.println("InventorySort gametest rebound screenshot: " + reboundScreenshot.toAbsolutePath());

            clickButton(context, input, "inventorysort.config.done");
            context.waitFor(client -> client.gui.screen() == null);
            context.waitTicks(4);

            // ---- Rebound C sorts columns in the real inventory -----------
            installFixture(context, singleplayer);
            input.pressKey(options -> options.keyInventory);
            context.waitForScreen(InventoryScreen.class);
            context.waitTicks(3);
            input.pressKey(InputConstants.KEY_C);
            context.waitTicks(12);
            assertMainLayout(context,
                    0, Items.DIAMOND, 40,
                    1, Items.DIRT, 64,
                    2, Items.STONE, 64,
                    10, Items.DIRT, 1,
                    11, Items.STONE, 5);
            assertHotbarMarker(context);
            input.pressKey(options -> options.keyInventory);
            context.waitFor(client -> client.gui.screen() == null);
            context.waitTicks(3);

            // ---- R,C opens settings in-game; edit a modifier key ----------
            input.holdKey(InputConstants.KEY_R);
            context.waitTick();
            input.pressKey(InputConstants.KEY_C);
            context.waitTicks(4);
            input.releaseKey(InputConstants.KEY_R);
            context.waitForScreen(ModConfigScreen.class);
            context.waitTicks(3);
            clickButton(context, input, "inventorysort.config.tab.modifiers");
            context.waitTicks(3);
            Path modifierScreenshot = context.takeScreenshot("inventory-settings-modifiers-defaults");
            System.out.println("InventorySort gametest modifier page screenshot: " + modifierScreenshot.toAbsolutePath());
            // Row 1 is Move All (IPN default Left Shift). Rebind it to G.
            clickBindingRow(context, input, 1);
            input.pressKey(InputConstants.KEY_G);
            context.waitTicks(3);
            assertEquals(InputConstants.KEY_G, HotkeySettings.modifierCode(ModifierBinding.MOVE_ALL),
                    "config UI should rebind Move All modifier to G");
            HotkeySettings.reload();
            assertEquals(InputConstants.KEY_G, HotkeySettings.modifierCode(ModifierBinding.MOVE_ALL),
                    "rebound modifier must survive a fresh reload from disk");
            clickButton(context, input, "inventorysort.config.done");
            context.waitFor(client -> client.gui.screen() == null);
            context.waitTicks(4);

            // ---- The rebound G modifier actually drives Move All ----------
            installFixture(context, singleplayer);
            setPlayerItem(context, singleplayer, 17, Items.EMERALD, 3);
            openTestChest(singleplayer);
            context.waitForScreen(ContainerScreen.class);
            context.waitTicks(6);
            installChestItems(context, singleplayer);
            moveToMoveButton(context, true);
            input.holdKey(InputConstants.KEY_G);
            context.waitTick();
            input.pressMouse(0);
            context.waitTicks(6);
            input.releaseKey(InputConstants.KEY_G);
            context.waitTicks(12);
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
            context.runOnClient(client -> client.player.closeContainer());
            context.waitFor(client -> client.gui.screen() == null);
            context.waitTicks(3);

            // ---- Reset Defaults button restores IPN defaults on disk -------
            input.holdKey(InputConstants.KEY_R);
            context.waitTick();
            input.pressKey(InputConstants.KEY_C);
            context.waitTicks(4);
            input.releaseKey(InputConstants.KEY_R);
            context.waitForScreen(ModConfigScreen.class);
            context.waitTicks(3);
            clickButton(context, input, "inventorysort.config.reset");
            context.waitTicks(4);
            HotkeySettings.reload();
            assertEquals(KeyChord.of(InputConstants.KEY_R), HotkeySettings.chord(HotkeyAction.SORT_INVENTORY),
                    "reset should restore R sort");
            assertEquals(KeyChord.empty(), HotkeySettings.chord(HotkeyAction.SORT_IN_COLUMNS),
                    "reset should restore unbound Sort in Columns");
            assertEquals(KeyChord.empty(), HotkeySettings.chord(HotkeyAction.SORT_IN_ROWS),
                    "reset should restore unbound Sort in Rows");
            assertEquals(KeyChord.of(InputConstants.KEY_R, InputConstants.KEY_T),
                    HotkeySettings.chord(HotkeyAction.MOVE_ITEMS), "reset should restore R,T Move Items");
            assertEquals(KeyChord.of(InputConstants.KEY_R, InputConstants.KEY_C),
                    HotkeySettings.chord(HotkeyAction.OPEN_CONFIG_MENU), "reset should restore R,C Open Settings");
            for (ModifierBinding binding : ModifierBinding.values()) {
                assertEquals(binding.defaultKey(), HotkeySettings.modifierCode(binding),
                        "reset should restore modifier " + binding.id());
            }
            clickButton(context, input, "inventorysort.config.done");
            context.waitFor(client -> client.gui.screen() == null);
            context.waitTicks(4);
        } finally {
            HotkeySettings.resetDefaults();
            setSortMode(SortMode.DEFAULT);
            context.runOnClient(client -> HotkeyManager.resetState());
            context.runOnClient(client -> {
                if (client.gui.screen() instanceof ModConfigScreen) {
                    client.gui.setScreen(null);
                }
            });
        }
    }

    private static void installFixture(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
        singleplayer.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            Inventory inventory = player.getInventory();
            inventory.clearContent();
            inventory.setItem(0, new ItemStack(Items.GOLD_INGOT, 7));
            inventory.setItem(9, new ItemStack(Items.DIAMOND, 10));
            inventory.setItem(10, new ItemStack(Items.STONE, 5));
            inventory.setItem(11, new ItemStack(Items.DIAMOND, 30));
            inventory.setItem(13, new ItemStack(Items.DIRT, 64));
            inventory.setItem(14, new ItemStack(Items.STONE, 64));
            inventory.setItem(16, new ItemStack(Items.DIRT, 1));
            player.containerMenu.broadcastChanges();
            player.inventoryMenu.broadcastChanges();
        });
        context.waitTicks(5);
    }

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

    private static void openTestChest(TestSingleplayerContext singleplayer) {
        singleplayer.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            SimpleContainer chest = new SimpleContainer(27);
            player.openMenu(new SimpleMenuProvider(
                    (syncId, playerInventory, ignored) -> ChestMenu.threeRows(syncId, playerInventory, chest),
                    Component.literal("Hotkey Test Chest")));
        });
    }

    private static void installChestItems(ClientGameTestContext context,
                                          TestSingleplayerContext singleplayer,
                                          Object... triples) {
        singleplayer.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            if (!(player.containerMenu instanceof ChestMenu chestMenu)) {
                throw new AssertionError("expected an open ChestMenu, got " + player.containerMenu);
            }
            chestMenu.getContainer().clearContent();
            for (int i = 0; i < triples.length; i += 3) {
                chestMenu.getContainer().setItem((Integer) triples[i],
                        new ItemStack((Item) triples[i + 1], (Integer) triples[i + 2]));
            }
            chestMenu.broadcastChanges();
        });
        context.waitTicks(6);
    }

    private static void clickBindingRow(ClientGameTestContext context, TestInput input, int row) {
        double[] center = context.computeOnClient(client -> {
            if (!(client.gui.screen() instanceof ModConfigScreen screen)) {
                throw new AssertionError("expected ModConfigScreen, got " + client.gui.screen());
            }
            List<Button> rows = new ArrayList<>();
            for (GuiEventListener child : screen.children()) {
                if (child instanceof Button button && button.getWidth() == ModConfigScreen.BINDING_WIDTH) {
                    rows.add(button);
                }
            }
            rows.sort(Comparator.comparingInt(AbstractWidget::getY));
            if (row < 0 || row >= rows.size()) {
                throw new AssertionError("binding row " + row + " not present; rows=" + rows.size());
            }
            Button button = rows.get(row);
            return new double[]{button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0};
        });
        moveCursorToScreenPoint(context, center[0], center[1]);
        input.pressMouse(0);
        context.waitTicks(3);
    }

    private static void clickButton(ClientGameTestContext context, TestInput input, String translationKey) {
        double[] center = context.computeOnClient(client -> {
            if (!(client.gui.screen() instanceof Screen screen)) {
                throw new AssertionError("expected a screen, got " + client.gui.screen());
            }
            String wanted = Component.translatable(translationKey).getString();
            for (GuiEventListener child : screen.children()) {
                if (child instanceof Button button && button.getMessage().getString().equals(wanted)) {
                    return new double[]{button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0};
                }
            }
            throw new AssertionError("button not found: " + wanted);
        });
        moveCursorToScreenPoint(context, center[0], center[1]);
        input.pressMouse(0);
        context.waitTicks(3);
    }

    private static void moveToSlotCenter(ClientGameTestContext context, int menuSlot) {
        double[] center = context.computeOnClient(client -> {
            if (!(client.gui.screen() instanceof AbstractContainerScreen<?> screen)) {
                throw new AssertionError("expected container screen, got " + client.gui.screen());
            }
            ContainerScreenAccessor geometry = (ContainerScreenAccessor) screen;
            Slot slot = screen.getMenu().slots.get(menuSlot);
            return new double[]{
                    geometry.inventorysort$getLeftPos() + slot.x + 8,
                    geometry.inventorysort$getTopPos() + slot.y + 8
            };
        });
        moveCursorToScreenPoint(context, center[0], center[1]);
    }

    private static void moveToMoveButton(ClientGameTestContext context, boolean toContainer) {
        double[] center = context.computeOnClient(client -> {
            if (!(client.gui.screen() instanceof ContainerScreen screen)) {
                throw new AssertionError("expected chest screen, got " + client.gui.screen());
            }
            ContainerScreenAccessor geometry = (ContainerScreenAccessor) screen;
            double y = toContainer
                    ? geometry.inventorysort$getTopPos() + geometry.inventorysort$getImageHeight() - 85 - 5
                    : geometry.inventorysort$getTopPos() + 5 + 5;
            return new double[]{
                    geometry.inventorysort$getLeftPos() + geometry.inventorysort$getImageWidth() - 7 - 5,
                    y
            };
        });
        moveCursorToScreenPoint(context, center[0], center[1]);
    }

    private static void moveToPlayerSideSortButton(ClientGameTestContext context, int index) {
        double[] center = context.computeOnClient(client -> {
            if (!(client.gui.screen() instanceof ContainerScreen screen)) {
                throw new AssertionError("expected chest screen, got " + client.gui.screen());
            }
            ContainerScreenAccessor geometry = (ContainerScreenAccessor) screen;
            return new double[]{
                    geometry.inventorysort$getLeftPos() + geometry.inventorysort$getImageWidth()
                            - 7 - 34 - 12 + 5 + 12 * index,
                    geometry.inventorysort$getTopPos() + geometry.inventorysort$getImageHeight()
                            - 85 - 5
            };
        });
        moveCursorToScreenPoint(context, center[0], center[1]);
    }

    private static void moveCursorToScreenPoint(ClientGameTestContext context, double screenX, double screenY) {
        double[] raw = context.computeOnClient(client -> new double[]{
                screenX * client.getWindow().getScreenWidth() / client.getWindow().getGuiScaledWidth(),
                screenY * client.getWindow().getScreenHeight() / client.getWindow().getGuiScaledHeight()
        });
        context.getInput().setCursorPos(raw[0], raw[1]);
        context.waitTicks(2);
    }

    private static void assertMainLayout(ClientGameTestContext context, Object... triples) {
        Map<Integer, ExpectedStack> expected = toExpectedMap(triples);
        context.runOnClient(client -> {
            Inventory inventory = client.player.getInventory();
            for (int main = 0; main < 27; main++) {
                assertStack("main slot " + main, inventory.getItem(9 + main), expected.get(main));
            }
        });
    }

    private static void assertContainerLayout(ClientGameTestContext context, Object... triples) {
        Map<Integer, ExpectedStack> expected = toExpectedMap(triples);
        context.runOnClient(client -> {
            if (!(client.gui.screen() instanceof ContainerScreen screen)) {
                throw new AssertionError("expected chest screen, got " + client.gui.screen());
            }
            AbstractContainerMenu menu = screen.getMenu();
            for (int slot = 0; slot < 27; slot++) {
                assertStack("chest slot " + slot, menu.slots.get(slot).getItem(), expected.get(slot));
            }
        });
    }

    private static Map<Integer, ExpectedStack> toExpectedMap(Object... triples) {
        Map<Integer, ExpectedStack> expected = new HashMap<>();
        for (int i = 0; i < triples.length; i += 3) {
            expected.put((Integer) triples[i], new ExpectedStack((Item) triples[i + 1], (Integer) triples[i + 2]));
        }
        return expected;
    }

    private static void assertStack(String label, ItemStack actual, ExpectedStack wanted) {
        if (wanted == null) {
            if (!actual.isEmpty()) {
                throw new AssertionError(label + " should be empty, got " + actual.getCount() + "x " + actual.getItem());
            }
        } else if (actual.isEmpty() || actual.getItem() != wanted.item() || actual.getCount() != wanted.count()) {
            throw new AssertionError(label + " should be " + wanted.count() + "x " + wanted.item()
                    + ", got " + actual.getCount() + "x " + (actual.isEmpty() ? "empty" : actual.getItem()));
        }
    }

    private static void assertHotbarMarker(ClientGameTestContext context) {
        context.runOnClient(client -> {
            ItemStack marker = client.player.getInventory().getItem(0);
            if (marker.getItem() != Items.GOLD_INGOT || marker.getCount() != 7) {
                throw new AssertionError("hotbar marker changed: " + marker.getCount() + "x " + marker.getItem());
            }
        });
    }

    private static void assertCursorEmpty(ClientGameTestContext context) {
        context.runOnClient(client -> {
            if (client.gui.screen() instanceof AbstractContainerScreen<?> screen
                    && !screen.getMenu().getCarried().isEmpty()) {
                throw new AssertionError("cursor still holds " + screen.getMenu().getCarried());
            }
        });
    }

    private static void setSortMode(SortMode target) {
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

    private static void assertTrue(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }

    private record ExpectedStack(Item item, int count) {
    }
}
