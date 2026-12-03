package com.genxworld.perf.mixin;

import com.genxworld.perf.PerfConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Skip drawing far-away entities. Players, bosses, glowing and ridden entities are always drawn. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void genxperf$distanceCull(Entity entity, Frustum frustum, double camX, double camY, double camZ, float partialTick, CallbackInfoReturnable<Boolean> cir) {
        if (!PerfConfig.enabled || entity instanceof Player || entity.isCurrentlyGlowing() || entity.isVehicle() || entity.isPassenger()) return;
        EntityType<?> t = entity.getType();
        if (t == EntityTypes.ENDER_DRAGON || t == EntityTypes.WITHER) return;
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.getCameraEntity()) return;
        boolean item = entity instanceof ItemEntity || entity instanceof ExperienceOrb;
        int limit = item ? PerfConfig.itemDistance : PerfConfig.entityDistance;
        if (limit <= 0) return;
        if (entity.distanceToSqr(camX, camY, camZ) > (double) limit * limit) cir.setReturnValue(false);
    }
}
