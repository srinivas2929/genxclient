package com.genxworld.client.mixin;

import com.genxworld.client.module.Modules;
import com.genxworld.client.modules.VisualModules;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void genx$zoom(CallbackInfoReturnable<Float> cir) {
        float m = VisualModules.Zoom.fovMultiplier();
        if (m != 1f) cir.setReturnValue(cir.getReturnValue() * m);
    }

    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
    private void genx$noHurtCam(CallbackInfo ci) {
        if (Modules.on(VisualModules.NoHurtCam.class)) ci.cancel();
    }
}
