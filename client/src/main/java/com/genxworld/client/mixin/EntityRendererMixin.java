package com.genxworld.client.mixin;

import com.genxworld.client.modules.TierTagger;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tier Tagger on name tags above players. */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    @Inject(method = "getNameTag", at = @At("RETURN"), cancellable = true)
    private void genx$tier(Entity entity, CallbackInfoReturnable<Component> cir) {
        if (!(entity instanceof Player p) || cir.getReturnValue() == null) return;
        try { cir.setReturnValue(TierTagger.decorate(cir.getReturnValue(), p.getUUID(), p.getGameProfile().name(), false)); }
        catch (Throwable ignored) {}
    }
}
