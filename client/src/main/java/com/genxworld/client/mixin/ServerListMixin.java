package com.genxworld.client.mixin;

import com.genxworld.client.util.PinnedServer;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** mc.genxworld.in is always first and cannot be deleted or moved. */
@Mixin(ServerList.class)
public abstract class ServerListMixin {
    @Inject(method = "load", at = @At("RETURN"))   // RETURN: load() returns early when servers.dat is missing
    private void genx$pin(CallbackInfo ci) {
        ServerList self = (ServerList) (Object) this;
        if (PinnedServer.ensure(self)) self.save();
    }

    @Inject(method = "remove", at = @At("HEAD"), cancellable = true)
    private void genx$noRemove(ServerData data, CallbackInfo ci) {
        if (PinnedServer.isPinned(data)) ci.cancel();
    }

    @Inject(method = "swap", at = @At("HEAD"), cancellable = true)
    private void genx$noSwap(int a, int b, CallbackInfo ci) {
        if ((a == 0 || b == 0) && PinnedServer.pinnedAtTop((ServerList) (Object) this)) ci.cancel();
    }
}
