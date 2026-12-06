package com.genxworld.client.mixin;

import com.genxworld.client.modules.ShulkerTooltip;
import com.genxworld.client.modules.StatusHud;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @Inject(method = "getTooltipImage", at = @At("RETURN"), cancellable = true)
    private void genx$shulker(CallbackInfoReturnable<Optional<TooltipComponent>> cir) {
        try {
            Optional<TooltipComponent> o = ShulkerTooltip.image((ItemStack) (Object) this);
            if (o != null) cir.setReturnValue(o);
        } catch (Throwable ignored) {}
    }

    @Inject(method = "getTooltipLines", at = @At("RETURN"), cancellable = true)
    private void genx$food(Item.TooltipContext ctx, Player player, TooltipFlag flag, CallbackInfoReturnable<List<Component>> cir) {
        try {
            List<Component> lines = new ArrayList<>(cir.getReturnValue());
            int before = lines.size();
            StatusHud.Saturation.addTooltip((ItemStack) (Object) this, lines);
            if (lines.size() != before) cir.setReturnValue(lines);
        } catch (Throwable ignored) {}
    }
}
