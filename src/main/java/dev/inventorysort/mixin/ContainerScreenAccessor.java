package dev.inventorysort.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read-only access to the vanilla GUI geometry needed by the sort buttons. */
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
    @Accessor("leftPos")
    int inventorysort$getLeftPos();

    @Accessor("topPos")
    int inventorysort$getTopPos();

    @Accessor("imageWidth")
    int inventorysort$getImageWidth();

    @Accessor("imageHeight")
    int inventorysort$getImageHeight();
}
