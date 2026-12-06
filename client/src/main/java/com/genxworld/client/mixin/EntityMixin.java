package com.genxworld.client.mixin;

import com.genxworld.client.modules.CameraMods;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mouse turning: Free Look takes it over, Zoom slows it down. */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void genx$turn(double dx, double dy, CallbackInfo ci) {
        if ((Object) this != Minecraft.getInstance().player) return;
        if (CameraMods.FreeLook.active()) { CameraMods.FreeLook.turn(dx, dy); ci.cancel(); }
    }

    @ModifyVariable(method = "turn", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private double genx$zoomX(double dx) {
        return (Object) this == Minecraft.getInstance().player ? dx * CameraMods.Zoom.mouseScale() : dx;
    }

    @ModifyVariable(method = "turn", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private double genx$zoomY(double dy) {
        return (Object) this == Minecraft.getInstance().player ? dy * CameraMods.Zoom.mouseScale() : dy;
    }
}
