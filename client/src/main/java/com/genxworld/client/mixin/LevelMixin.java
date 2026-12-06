package com.genxworld.client.mixin;

import com.genxworld.client.modules.WorldMods;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Weather Changer: only the client's view of rain and thunder changes. */
@Mixin(Level.class)
public abstract class LevelMixin {
    @Inject(method = "getRainLevel", at = @At("RETURN"), cancellable = true)
    private void genx$rain(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (!((Object) this instanceof ClientLevel)) return;
        float r = WorldMods.WeatherChanger.rain();
        if (r >= 0) cir.setReturnValue(r);
    }

    @Inject(method = "getThunderLevel", at = @At("RETURN"), cancellable = true)
    private void genx$thunder(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (!((Object) this instanceof ClientLevel)) return;
        float r = WorldMods.WeatherChanger.thunder();
        if (r >= 0) cir.setReturnValue(r);
    }
}
