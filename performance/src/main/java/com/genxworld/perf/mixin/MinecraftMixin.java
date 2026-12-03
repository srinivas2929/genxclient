package com.genxworld.perf.mixin;

import com.genxworld.perf.PerfConfig;
import com.genxworld.perf.PerfState;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void genxperf$tick(CallbackInfo ci) {
        PerfState.particlesThisTick = 0;
    }

    /**
     * Background FPS limiter. Changes the effective frame cap only — the user's
     * "Max Framerate" option (and options.txt) is never modified.
     */
    @Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true)
    private void genxperf$backgroundFps(CallbackInfoReturnable<Integer> cir) {
        if (!PerfConfig.enabled) return;
        Minecraft mc = (Minecraft) (Object) this;
        long window = GLFW.glfwGetCurrentContext();
        int limit = cir.getReturnValue();
        if (window != 0 && GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_ICONIFIED) == GLFW.GLFW_TRUE) {
            cir.setReturnValue(Math.min(limit, PerfConfig.minimizedFps));
        } else if (!mc.isWindowActive() && PerfConfig.backgroundFps > 0) {
            cir.setReturnValue(Math.min(limit, PerfConfig.backgroundFps));
        }
    }
}
