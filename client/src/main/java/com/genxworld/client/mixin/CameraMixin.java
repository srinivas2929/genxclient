package com.genxworld.client.mixin;

import com.genxworld.client.modules.VisualModules;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zoom: in 26.3 the world FOV is computed by Camera.calculateFov. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void genx$zoom(float partialTick, CallbackInfoReturnable<Float> cir) {
        float m = VisualModules.Zoom.fovMultiplier();
        if (m != 1f) cir.setReturnValue(cir.getReturnValue() * m);
    }
}
