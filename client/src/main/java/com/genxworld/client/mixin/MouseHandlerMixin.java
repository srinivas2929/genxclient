package com.genxworld.client.mixin;

import com.genxworld.client.modules.CameraMods;
import com.genxworld.client.util.Input;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Inject(method = "onButton", at = @At("HEAD"))
    private void genx$button(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
        Input.onMouseButton(info.button(), action != 0);
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void genx$scroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
        if (Minecraft.getInstance().gui.screen() == null && CameraMods.Zoom.onScroll(yOffset)) ci.cancel();
    }
}
