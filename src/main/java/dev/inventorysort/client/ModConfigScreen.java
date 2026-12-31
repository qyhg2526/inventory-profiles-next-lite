package dev.inventorysort.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.inventorysort.core.KeyChord;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Settings screen shown from Mod Menu (or via the IPN-style R,C hotkey).
 * Page 1 edits action hotkeys, page 2 edits hold-key modifiers. Changes are
 * saved immediately to config/inventorysort-hotkeys.properties.
 */
public final class ModConfigScreen extends Screen {
    private static final int PANEL_WIDTH = 300;
    public static final int BINDING_WIDTH = 150;
    public static final int ROW_START_Y = 76;
    public static final int ROW_STEP = 22;
    private static final int COLORS = 0xFFFFFFFF;
    private static final int HINT_COLOR = 0xFFFFE08A;

    private final Screen parent;
    private int page;
    private HotkeyAction capturingHotkey;
    private ModifierBinding capturingModifier;
    private final List<Integer> capturedOrder = new ArrayList<>();
    private final Set<Integer> stillHeld = new LinkedHashSet<>();
    private Button activeCaptureButton;

    public ModConfigScreen(Screen parent) {
        super(Component.translatable("inventorysort.config.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        HotkeySettings.ensureLoaded();
        activeCaptureButton = null;
        int left = (width - PANEL_WIDTH) / 2;
        int buttonX = left + PANEL_WIDTH - BINDING_WIDTH;

        // Category tabs.
        int tabWidth = 96;
        int tabX = (width - (tabWidth * 2 + 8)) / 2;
        Button hotkeyTab = Button.builder(Component.translatable("inventorysort.config.tab.hotkeys"), b -> switchPage(0))
                .bounds(tabX, 27, tabWidth, 20).build();
        hotkeyTab.active = page != 0;
        addRenderableWidget(hotkeyTab);
        Button modifierTab = Button.builder(Component.translatable("inventorysort.config.tab.modifiers"), b -> switchPage(1))
                .bounds(tabX + tabWidth + 8, 27, tabWidth, 20).build();
        modifierTab.active = page != 1;
        addRenderableWidget(modifierTab);

        if (page == 0) {
            HotkeyAction[] actions = HotkeyAction.values();
            for (int row = 0; row < actions.length; row++) {
                HotkeyAction action = actions[row];
                int y = ROW_START_Y + row * ROW_STEP;
                Component label = capturingHotkey == action
                        ? capturingLabel()
                        : HotkeyManager.displayChord(HotkeySettings.chord(action));
                Button button = Button.builder(label, b -> beginHotkeyCapture(action, b))
                        .bounds(buttonX, y, BINDING_WIDTH, 20)
                        .tooltip(Tooltip.create(Component.translatable(action.descriptionKey())))
                        .build();
                if (capturingHotkey == action) {
                    activeCaptureButton = button;
                }
                addRenderableWidget(button);
            }
        } else {
            ModifierBinding[] modifiers = ModifierBinding.values();
            for (int row = 0; row < modifiers.length; row++) {
                ModifierBinding binding = modifiers[row];
                int y = ROW_START_Y + row * ROW_STEP;
                Component label = capturingModifier == binding
                        ? Component.translatable("inventorysort.config.press_key")
                        : HotkeyManager.displayModifier(HotkeySettings.modifierCode(binding));
                Button button = Button.builder(label, b -> beginModifierCapture(binding, b))
                        .bounds(buttonX, y, BINDING_WIDTH, 20)
                        .tooltip(Tooltip.create(Component.translatable(binding.translationKey() + ".tooltip")))
                        .build();
                if (capturingModifier == binding) {
                    activeCaptureButton = button;
                }
                addRenderableWidget(button);
            }
        }

        // Footer: reset every binding, or return to the parent screen.
        int footerWidth = 100;
        int footerGap = 8;
        int footerX = (width - (footerWidth * 2 + footerGap)) / 2;
        int footerY = height - 27;
        addRenderableWidget(Button.builder(Component.translatable("inventorysort.config.reset"), b -> {
                    cancelCapture();
                    HotkeySettings.resetDefaults();
                    rebuildWidgets();
                }).bounds(footerX, footerY, footerWidth, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("inventorysort.config.done"), b -> onClose())
                .bounds(footerX + footerWidth + footerGap, footerY, footerWidth, 20).build());
    }

    private void switchPage(int nextPage) {
        if (page == nextPage) {
            return;
        }
        cancelCapture();
        page = nextPage;
        rebuildWidgets();
    }

    private Component capturingLabel() {
        Component suffix = capturedOrder.isEmpty()
                ? Component.empty()
                : Component.literal(" ").append(HotkeyManager.displayChord(KeyChord.ofList(capturedOrder)));
        return Component.translatable("inventorysort.config.press_keys").append(suffix);
    }

    private void beginHotkeyCapture(HotkeyAction action, Button button) {
        if (activeCaptureButton != null && activeCaptureButton != button) {
            activeCaptureButton.setMessage(capturingHotkey != null
                    ? HotkeyManager.displayChord(HotkeySettings.chord(capturingHotkey))
                    : HotkeyManager.displayModifier(HotkeySettings.modifierCode(capturingModifier)));
        }
        capturingModifier = null;
        capturingHotkey = action;
        capturedOrder.clear();
        stillHeld.clear();
        activeCaptureButton = button;
        button.setMessage(capturingLabel());
    }

    private void beginModifierCapture(ModifierBinding binding, Button button) {
        if (activeCaptureButton != null && activeCaptureButton != button) {
            activeCaptureButton.setMessage(capturingHotkey != null
                    ? HotkeyManager.displayChord(HotkeySettings.chord(capturingHotkey))
                    : HotkeyManager.displayModifier(HotkeySettings.modifierCode(capturingModifier)));
        }
        capturingHotkey = null;
        capturingModifier = binding;
        capturedOrder.clear();
        stillHeld.clear();
        activeCaptureButton = button;
        button.setMessage(Component.translatable("inventorysort.config.press_single_key"));
    }

    private void cancelCapture() {
        capturingHotkey = null;
        capturingModifier = null;
        capturedOrder.clear();
        stillHeld.clear();
        activeCaptureButton = null;
    }

    private void updateCaptureLabel() {
        if (capturingHotkey != null && activeCaptureButton != null) {
            activeCaptureButton.setMessage(capturingLabel());
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = InputConstants.getKey(event).getValue();
        if (capturingHotkey != null) {
            if (key == InputConstants.KEY_ESCAPE) {
                cancelCapture();
                rebuildWidgets();
                return true;
            }
            if (key == InputConstants.KEY_BACKSPACE) {
                HotkeyAction action = capturingHotkey;
                cancelCapture();
                HotkeySettings.clearChord(action);
                rebuildWidgets();
                return true;
            }
            if (key != InputConstants.KEY_ESCAPE && key != InputConstants.KEY_BACKSPACE
                    && capturedOrder.size() < 4 && !capturedOrder.contains(key)) {
                capturedOrder.add(key);
                stillHeld.add(key);
                updateCaptureLabel();
            }
            return true;
        }
        if (capturingModifier != null) {
            if (key == InputConstants.KEY_ESCAPE) {
                cancelCapture();
                rebuildWidgets();
                return true;
            }
            int code = key == InputConstants.KEY_BACKSPACE ? -1 : key;
            if (code > 0 || code == -1) {
                ModifierBinding binding = capturingModifier;
                cancelCapture();
                HotkeySettings.setModifier(binding, code);
                rebuildWidgets();
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (capturingHotkey == null) {
            return super.keyReleased(event);
        }
        int key = InputConstants.getKey(event).getValue();
        if (!stillHeld.remove(key)) {
            return true;
        }
        if (!stillHeld.isEmpty()) {
            return true;
        }
        if (!capturedOrder.isEmpty()) {
            HotkeyAction action = capturingHotkey;
            KeyChord chord = KeyChord.ofList(capturedOrder);
            cancelCapture();
            HotkeySettings.setChord(action, chord);
            rebuildWidgets();
        }
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTicks);
        graphics.centeredText(font, title, width / 2, 11, 0xFFFFFFFF);
        Component hint1 = Component.translatable(page == 0
                ? "inventorysort.config.hint.hotkeys1" : "inventorysort.config.hint.modifiers1");
        Component hint2 = Component.translatable(page == 0
                ? "inventorysort.config.hint.hotkeys2" : "inventorysort.config.hint.modifiers2");
        graphics.centeredText(font, hint1, width / 2, 51, HINT_COLOR);
        graphics.centeredText(font, hint2, width / 2, 62, HINT_COLOR);

        int left = (width - PANEL_WIDTH) / 2;
        int textX = left + 4;
        if (page == 0) {
            HotkeyAction[] actions = HotkeyAction.values();
            for (int row = 0; row < actions.length; row++) {
                int y = ROW_START_Y + row * ROW_STEP + 6;
                graphics.text(font, Component.translatable(actions[row].translationKey()), textX, y, COLORS);
            }
        } else {
            ModifierBinding[] modifiers = ModifierBinding.values();
            for (int row = 0; row < modifiers.length; row++) {
                int y = ROW_START_Y + row * ROW_STEP + 6;
                graphics.text(font, Component.translatable(modifiers[row].translationKey()), textX, y, COLORS);
            }
        }
    }

    @Override
    public void onClose() {
        cancelCapture();
        HotkeySettings.ensureLoaded();
        if (minecraft != null) {
            minecraft.gui.setScreen(parent);
        }
    }
}
