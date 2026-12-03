package com.genxworld.client.mixin;

import com.genxworld.client.modules.VisualModules;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Makes sure Fullbright never gets written into options.txt. */
@Mixin(Options.class)
public abstract class OptionsMixin {
    @Inject(method = "save", at = @At("HEAD"))
    private void genx$saveStart(CallbackInfo ci) { VisualModules.Fullbright.saving = true; }

    @Inject(method = "save", at = @At("TAIL"))
    private void genx$saveEnd(CallbackInfo ci) { VisualModules.Fullbright.saving = false; }
}
