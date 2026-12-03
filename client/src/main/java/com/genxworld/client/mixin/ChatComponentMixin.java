package com.genxworld.client.mixin;

import com.genxworld.client.module.Modules;
import com.genxworld.client.modules.UtilityModules;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
    @ModifyVariable(
        method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
        at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Component genx$chat(Component msg) {
        UtilityModules.AutoGG gg = Modules.get(UtilityModules.AutoGG.class);
        if (gg != null && gg.isEnabled()) gg.onChat(msg.getString());
        return msg;
    }
}
