package dev.inventorysort.mixin;

import com.mojang.blaze3d.platform.Window;
import dev.inventorysort.client.SortButtons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Minecraft 26.4 routes scrolling through ContainerEventHandler's default
 * mouseScrolled method rather than an AbstractContainerScreen override, so
 * intercept the wheel when it is over our regular sort button before the
 * screen/children see it. No other scroll input is changed.
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void inventorysort$onScroll(long windowHandle,
                                       double horizontalAmount,
                                       double verticalAmount,
                                       CallbackInfo callbackInfo) {
        Minecraft client = Minecraft.getInstance();
        Screen screen = client.gui.screen();
        if (!(screen instanceof AbstractContainerScreen<?> containerScreen)) {
            return;
        }
        MouseHandler self = (MouseHandler) (Object) this;
        Window window = client.getWindow();
        double mouseX = self.getScaledXPos(window);
        double mouseY = self.getScaledYPos(window);
        if (SortButtons.mouseScrolled(containerScreen, mouseX, mouseY, verticalAmount)) {
            callbackInfo.cancel();
        }
    }

}
