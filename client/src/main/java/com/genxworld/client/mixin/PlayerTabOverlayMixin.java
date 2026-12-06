package com.genxworld.client.mixin;

import com.genxworld.client.modules.TierTagger;
import com.genxworld.client.modules.UtilityMods;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {
    @Inject(method = "extractPingIcon", at = @At("HEAD"), cancellable = true)
    private void genx$ping(GuiGraphicsExtractor g, int width, int x, int y, PlayerInfo info, CallbackInfo ci) {
        if (UtilityMods.TabList.replacePing()) { UtilityMods.TabList.drawPing(g, width, x, y, info); ci.cancel(); }
    }

    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
    private void genx$tier(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
        try { cir.setReturnValue(TierTagger.decorate(cir.getReturnValue(), info.getProfile().id(), info.getProfile().name(), true)); }
        catch (Throwable ignored) {}
    }
}
