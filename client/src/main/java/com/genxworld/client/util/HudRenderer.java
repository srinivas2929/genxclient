package com.genxworld.client.util;

import com.genxworld.client.module.HudModule;
import com.genxworld.client.module.Modules;
import com.genxworld.client.modules.HudModules;
import com.genxworld.client.modules.VisualModules;
import com.genxworld.client.ui.HudEditorScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Draws every enabled HUD module after the vanilla HUD. */
public final class HudRenderer {
    private HudRenderer() {}

    public static void render(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.hud.isHidden() || mc.player == null) return;
        HudModules.Clicks.sampleFrame();
        int w = g.guiWidth(), h = g.guiHeight();
        VisualModules.Crosshair ch = Modules.get(VisualModules.Crosshair.class);
        if (ch != null && ch.isEnabled() && mc.options.getCameraType().isFirstPerson() && mc.gui.screen() == null) ch.render(g, w, h);
        if (mc.gui.screen() instanceof HudEditorScreen) return;   // the editor draws its own previews
        for (HudModule m : Modules.hud()) {
            if (!m.isEnabled()) continue;
            try { m.render(g, mc.font, w, h, false); } catch (Throwable t) { /* never break the HUD */ }
        }
    }
}
