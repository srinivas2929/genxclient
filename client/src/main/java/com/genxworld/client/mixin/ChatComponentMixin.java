package com.genxworld.client.mixin;

import com.genxworld.client.modules.UtilityMods;
import com.genxworld.client.util.ChatLog;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
    /** Time stamps and stacking of repeated messages (Custom Chat). */
    @ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
        at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Component genx$rewrite(Component msg) {
        try { return UtilityMods.CustomChat.onMessage((ChatComponent) (Object) this, msg); }
        catch (Throwable t) { return msg; }
    }

    /**
     * Chat lag fix: vanilla writes every chat line to the log file on the game thread
     * (with two regular expressions per line). That small file write is what causes the
     * hitch when a message arrives, so it is moved to a background thread.
     */
    @Inject(method = "logChatMessage", at = @At("HEAD"), cancellable = true)
    private void genx$asyncLog(GuiMessage message, CallbackInfo ci) {
        ChatLog.log(message);
        ci.cancel();
    }

    @ModifyConstant(method = {"addMessageToDisplayQueue", "addMessageToQueue"}, constant = @Constant(intValue = 100))
    private int genx$history(int vanilla) {
        return UtilityMods.CustomChat.historyLimit(vanilla);
    }
}
