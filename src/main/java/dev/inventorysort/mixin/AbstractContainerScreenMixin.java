package dev.inventorysort.mixin;

import dev.inventorysort.client.SortButtons;
import dev.inventorysort.client.SwipeTransfer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds only our inventory controls and mouse gestures to container screens.
 * Mouse input hits our buttons/gestures before vanilla's slot handling, so a
 * held stack is not dropped or placed on an icon.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
    // extractContents draws the background and slots; subclasses override
    // extractRenderState (InventoryScreen, for example), but all of them go
    // through this common extraction method.
    @Inject(method = "extractContents", at = @At("TAIL"))
    private void inventorysort$render(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks,
                                      CallbackInfo callbackInfo) {
        SortButtons.render(graphics, (AbstractContainerScreen<?>) (Object) this, mouseX, mouseY);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void inventorysort$mouseClicked(MouseButtonEvent event,
                                            boolean doubled,
                                            CallbackInfoReturnable<Boolean> callbackInfo) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (SwipeTransfer.mouseClicked(screen, event)) {
            callbackInfo.setReturnValue(Boolean.TRUE);
            return;
        }
        if (SortButtons.mouseClicked(screen, event)) {
            callbackInfo.setReturnValue(Boolean.TRUE);
        }
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void inventorysort$mouseDragged(MouseButtonEvent event,
                                            double dragX,
                                            double dragY,
                                            CallbackInfoReturnable<Boolean> callbackInfo) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (SwipeTransfer.mouseDragged(screen, event)) {
            callbackInfo.setReturnValue(Boolean.TRUE);
        }
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"))
    private void inventorysort$mouseReleased(MouseButtonEvent event,
                                             CallbackInfoReturnable<Boolean> callbackInfo) {
        SwipeTransfer.mouseReleased((AbstractContainerScreen<?>) (Object) this, event);
    }
}
