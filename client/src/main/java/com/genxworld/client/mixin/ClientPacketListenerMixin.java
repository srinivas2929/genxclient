package com.genxworld.client.mixin;

import com.genxworld.client.util.LagWatch;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Times chat packet handling on the game thread (see LagWatch). */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    @Inject(method = {"handleSystemChat", "handlePlayerChat", "handleDisguisedChat"}, at = @At("HEAD"))
    private void genx$chatStart(CallbackInfo ci) { LagWatch.chatStart(); }

    @Inject(method = {"handleSystemChat", "handlePlayerChat", "handleDisguisedChat"}, at = @At("RETURN"))
    private void genx$chatEnd(CallbackInfo ci) { LagWatch.chatEnd(); }
}
