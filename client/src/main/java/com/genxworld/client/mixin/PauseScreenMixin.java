package com.genxworld.client.mixin;

import com.genxworld.client.config.ConfigStore;
import com.genxworld.client.ui.MenuExtras;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** GenX pause menu: logo watermark + a row of GenX buttons. */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {
    protected PauseScreenMixin(Component title) { super(title); }

    @Inject(method = "init", at = @At("TAIL"))
    private void genx$init(CallbackInfo ci) {
        if (!ConfigStore.pauseMenuExtras || !((PauseScreen) (Object) this).showsPauseMenu()) return;
        for (var b : MenuExtras.pauseButtons(this, this.width, this.height)) this.addRenderableWidget(b);
        this.addRenderableOnly((g, mx, my, d) -> MenuExtras.renderPauseBranding(g, this.width, this.height));
    }
}
