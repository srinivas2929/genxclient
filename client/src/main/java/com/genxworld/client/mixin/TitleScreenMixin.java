package com.genxworld.client.mixin;

import com.genxworld.client.ui.MenuExtras;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** GenX title screen extras: quick-join GEN X WORLD, mod menu button, watermark. */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
    protected TitleScreenMixin(Component title) { super(title); }

    @Inject(method = "init", at = @At("TAIL"))
    private void genx$init(CallbackInfo ci) {
        for (var b : MenuExtras.titleButtons(this, this.width, this.height)) this.addRenderableWidget(b);
        this.addRenderableOnly((g, mx, my, d) -> MenuExtras.renderTitleBranding(g, this.width, this.height));
        MenuExtras.onTitleShown();
    }
}
