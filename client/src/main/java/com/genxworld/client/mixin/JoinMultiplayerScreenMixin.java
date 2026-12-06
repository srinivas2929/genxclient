package com.genxworld.client.mixin;

import com.genxworld.client.util.PinnedServer;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** mc.genxworld.in can be joined, but its Delete and Edit buttons stay greyed out. */
@Mixin(JoinMultiplayerScreen.class)
public abstract class JoinMultiplayerScreenMixin {
    @Shadow protected ServerSelectionList serverSelectionList;
    @Shadow private Button editButton;
    @Shadow private Button deleteButton;

    @Inject(method = "onSelectedChange", at = @At("TAIL"))
    private void genx$lockPinned(CallbackInfo ci) {
        if (serverSelectionList != null && serverSelectionList.getSelected() instanceof ServerSelectionList.OnlineServerEntry e
            && PinnedServer.isPinned(e.getServerData())) {
            if (deleteButton != null) deleteButton.active = false;
            if (editButton != null) editButton.active = false;
        }
    }
}
