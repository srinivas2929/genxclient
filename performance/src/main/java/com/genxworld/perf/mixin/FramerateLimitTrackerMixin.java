package com.genxworld.perf.mixin;

import com.genxworld.perf.PerfConfig;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Background FPS limiter. Changes the effective frame cap only; the user's
 * "Max Framerate" option (and options.txt) is never modified.
 */
@Mixin(FramerateLimitTracker.class)
public abstract class FramerateLimitTrackerMixin {
    @Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true)
    private void genxperf$backgroundFps(CallbackInfoReturnable<Integer> cir) {
        if (!PerfConfig.enabled) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        Window window = mc.getWindow();
        if (window == null) return;
        int limit = cir.getReturnValue();
        if (window.isIconified() && PerfConfig.minimizedFps > 0) {
            cir.setReturnValue(Math.min(limit, PerfConfig.minimizedFps));
        } else if (!window.isFocused() && PerfConfig.backgroundFps > 0) {
            cir.setReturnValue(Math.min(limit, PerfConfig.backgroundFps));
        }
    }
}
