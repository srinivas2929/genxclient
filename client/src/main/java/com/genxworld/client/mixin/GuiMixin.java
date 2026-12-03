package com.genxworld.client.mixin;

import com.genxworld.client.module.Modules;
import com.genxworld.client.modules.VisualModules;
import com.genxworld.client.util.HudRenderer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class GuiMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void genx$renderHud(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        HudRenderer.render(g);
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void genx$crosshair(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        if (Modules.on(VisualModules.Crosshair.class)) ci.cancel();
    }
}
