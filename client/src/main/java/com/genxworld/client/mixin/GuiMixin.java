package com.genxworld.client.mixin;

import com.genxworld.client.config.ConfigStore;
import com.genxworld.client.ui.ServersScreen;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;

/** In 26.3 screens are owned by {@link Gui}. Swap vanilla multiplayer for the GenX one. */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void genx$setScreen(Screen screen, CallbackInfo ci) {
        if (screen instanceof JoinMultiplayerScreen jms && ConfigStore.customServerScreen) {
            ci.cancel();
            ((Gui) (Object) this).setScreen(new ServersScreen(parentOf(jms)));
        }
    }

    private static Screen parentOf(JoinMultiplayerScreen s) {
        try {
            for (Field f : JoinMultiplayerScreen.class.getDeclaredFields()) {
                if (Screen.class.isAssignableFrom(f.getType())) { f.setAccessible(true); Object v = f.get(s); if (v instanceof Screen p) return p; }
            }
        } catch (Exception ignored) {}
        return new TitleScreen();
    }
}
