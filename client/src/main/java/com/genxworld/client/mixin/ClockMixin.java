package com.genxworld.client.mixin;

import com.genxworld.client.modules.WorldMods;
import net.minecraft.client.ClientClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Time Changer: the client-side clock shows the chosen time of day. */
@Mixin(ClientClockManager.ClientClockInstance.class)
public abstract class ClockMixin {
    @Inject(method = "totalTicks", at = @At("RETURN"), cancellable = true)
    private void genx$time(CallbackInfoReturnable<Long> cir) {
        long t = WorldMods.TimeChanger.override(cir.getReturnValue());
        if (t >= 0) cir.setReturnValue(t);
    }
}
