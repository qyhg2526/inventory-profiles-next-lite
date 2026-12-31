package dev.inventorysort.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.inventorysort.client.HotkeyManager;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Feeds physical key presses/releases to the IPN-style GUI chord tracker. */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void inventorysort$onKeyPress(long window,
                                          int action,
                                          KeyEvent event,
                                          CallbackInfo callbackInfo) {
        int keyCode = InputConstants.getKey(event).getValue();
        if (HotkeyManager.onKey(Minecraft.getInstance(), action, keyCode)) {
            callbackInfo.cancel();
        }
    }
}
