package com.genxworld.client.mixin;

import com.genxworld.client.modules.VisualModules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fullbright: report a very high gamma to the renderer without touching options.txt. */
@Mixin(OptionInstance.class)
public abstract class OptionInstanceMixin {
    @Inject(method = "get", at = @At("HEAD"), cancellable = true)
    private void genx$fullbright(CallbackInfoReturnable<Object> cir) {
        if (!VisualModules.Fullbright.active()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.options != null && (Object) this == mc.options.gamma()) cir.setReturnValue(15.0D);
    }
}
