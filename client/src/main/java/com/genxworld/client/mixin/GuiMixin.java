package com.genxworld.client.mixin;

import com.genxworld.client.modules.UtilityMods;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Screens are owned by Gui in 26.3. UI Scaling switches size when a menu opens or closes. */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Inject(method = "setScreen", at = @At("HEAD"))
    private void genx$setScreen(Screen screen, CallbackInfo ci) {
        try { UtilityMods.UiScale.refresh(screen); } catch (Throwable ignored) {}
    }
}
