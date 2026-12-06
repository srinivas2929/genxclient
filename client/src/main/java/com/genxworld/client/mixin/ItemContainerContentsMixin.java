package com.genxworld.client.mixin;

import com.genxworld.client.modules.ShulkerTooltip;
import net.minecraft.world.item.component.ItemContainerContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hides the text list of items when the shulker preview picture is shown. */
@Mixin(ItemContainerContents.class)
public abstract class ItemContainerContentsMixin {
    @Inject(method = "addToTooltip", at = @At("HEAD"), cancellable = true)
    private void genx$hide(CallbackInfo ci) {
        if (ShulkerTooltip.hideItemList()) ci.cancel();
    }
}
