package com.genxworld.client.mixin;

import com.genxworld.client.modules.UtilityMods;
import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** UI Scaling: a different GUI size for menus and for the in-game HUD. */
@Mixin(Window.class)
public abstract class WindowMixin {
    @Shadow public abstract int calculateScale(int guiScale, boolean forceUnicode);
    @Unique private boolean genx$inner;

    @Inject(method = "calculateScale", at = @At("RETURN"), cancellable = true)
    private void genx$scale(int guiScale, boolean forceUnicode, CallbackInfoReturnable<Integer> cir) {
        if (genx$inner) return;
        int max;
        genx$inner = true;
        try { max = calculateScale(0, forceUnicode); } finally { genx$inner = false; }
        int s = UtilityMods.UiScale.override(max);
        if (s > 0) cir.setReturnValue(s);
    }
}
