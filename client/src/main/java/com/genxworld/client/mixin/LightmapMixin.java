package com.genxworld.client.mixin;

import com.genxworld.client.modules.VisualMods;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fullbright changes only the light values for this frame; options.txt is never touched. */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class LightmapMixin {
    @Inject(method = "extract", at = @At("TAIL"))
    private void genx$fullbright(LightmapRenderState state, float partialTick, CallbackInfo ci) {
        VisualMods.Fullbright.apply(state);
    }
}
