package com.genxworld.client.mixin;

import com.genxworld.client.modules.CameraMods;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zoom (field of view) and Free Look (camera angle). */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow protected abstract void setRotation(float yRot, float xRot);
    @Unique private boolean genx$aligning, genx$done, genx$inner;

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void genx$zoom(float partialTick, CallbackInfoReturnable<Float> cir) {
        float m = CameraMods.Zoom.fovMultiplier();
        if (m != 1f) cir.setReturnValue(cir.getReturnValue() * m);
    }

    @Inject(method = "alignWithEntity", at = @At("HEAD"))
    private void genx$alignStart(float partialTick, CallbackInfo ci) { genx$aligning = true; genx$done = false; }

    @Inject(method = "alignWithEntity", at = @At("RETURN"))
    private void genx$alignEnd(float partialTick, CallbackInfo ci) { genx$aligning = false; }

    /**
     * The first rotation set while following the player is replaced by the free-look angle.
     * The third-person distance check that follows uses it, so the camera never clips into walls.
     */
    @Inject(method = "setRotation", at = @At("HEAD"), cancellable = true)
    private void genx$freeLook(float yRot, float xRot, CallbackInfo ci) {
        if (genx$inner || !genx$aligning || genx$done || !CameraMods.FreeLook.active()) return;
        genx$done = true;
        genx$inner = true;
        try { setRotation(CameraMods.FreeLook.yaw(), CameraMods.FreeLook.pitch()); }
        finally { genx$inner = false; }
        ci.cancel();
    }
}
