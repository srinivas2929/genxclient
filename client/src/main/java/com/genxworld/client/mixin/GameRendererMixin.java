package com.genxworld.client.mixin;

import com.genxworld.client.modules.CameraMods;
import com.genxworld.client.modules.MotionBlur;
import com.genxworld.client.modules.VisualMods;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    /** Runs while Minecraft collects this frame's world overlays (hitboxes, block outline, TNT timers, beams). */
    @Inject(method = "extract", at = @At("HEAD"))
    private void genx$overlays(DeltaTracker delta, boolean renderLevel, CallbackInfo ci) {
        try { VisualMods.emitWorldOverlays(delta.getGameTimeDeltaPartialTick(false)); } catch (Throwable ignored) {}
    }

    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void genx$afterWorld(CallbackInfo ci) {
        MotionBlur.capture();
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void genx$hand(CallbackInfo ci) {
        if (CameraMods.Zoom.hideHand()) ci.cancel();
    }
}
