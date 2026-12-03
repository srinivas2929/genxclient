package com.genxworld.client.mixin;

import com.genxworld.client.module.Modules;
import com.genxworld.client.modules.VisualModules;
import com.genxworld.client.util.HudRenderer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In 26.3 the in-game HUD lives in {@link Hud} (split out of Gui). */
@Mixin(Hud.class)
public abstract class HudMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void genx$renderHud(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
        HudRenderer.render(g);
    }

    @Inject(method = "extractCrosshair", at = @At("HEAD"), cancellable = true)
    private void genx$crosshair(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
        if (Modules.on(VisualModules.Crosshair.class)) ci.cancel();
    }
}
