package com.genxworld.perf.mixin;

import com.genxworld.perf.PerfConfig;
import com.genxworld.perf.PerfState;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Particle-storm limiter: TNT, farms and big fights can't flood the renderer. */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void genxperf$limit(Particle particle, CallbackInfo ci) {
        int cap = PerfConfig.particlesPerTick;
        if (!PerfConfig.enabled || cap <= 0) return;
        if (++PerfState.particlesThisTick > cap) ci.cancel();
    }
}
