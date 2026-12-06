package com.genxworld.client;

import com.genxworld.client.config.ConfigStore;
import com.genxworld.client.module.ClientSettings;
import com.genxworld.client.module.HudModule;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Modules;
import com.genxworld.client.ui.Audit;
import com.genxworld.client.ui.HudEditorScreen;
import com.genxworld.client.ui.ModMenuScreen;
import com.genxworld.client.util.Input;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** GenX Client entrypoint. Everything is driven from a few vanilla hooks (see mixin/). */
public final class GenXClient implements ClientModInitializer {
    public static final String ID = "genxclient";
    public static final String NAME = "GenX Client";
    public static final Logger LOG = LoggerFactory.getLogger(NAME);
    /** The official GEN X WORLD server, always pinned at the top of the server list. */
    public static final String SERVER_NAME = "GEN X WORLD";
    public static final String SERVER_IP = "mc.genxworld.in";

    private static int saveCountdown = -1;
    private static boolean hintShown;

    @Override
    public void onInitializeClient() {
        Modules.init();
        ConfigStore.load();
        LOG.info("{} loaded with {} mods", NAME, Modules.visible().size());
    }

    /** End of every client tick (20 per second). */
    public static void tick(Minecraft mc) {
        ClientSettings cs = Modules.clientSettings();
        if (Input.pressed(cs.menuKey.code()) && mc.gui.screen() == null) mc.gui.setScreen(new ModMenuScreen(null));
        if (cs.hudKey.bound() && Input.pressed(cs.hudKey.code()) && mc.gui.screen() == null) mc.gui.setScreen(new HudEditorScreen(null));
        for (Module m : Modules.all()) {
            if (!m.isEnabled()) continue;
            try { m.onTick(mc); } catch (Throwable t) { LOG.error("mod {} tick failed", m.id, t); }
        }
        if (mc.player != null && !hintShown && cs.joinHint.on() && mc.player.tickCount > 60) {
            hintShown = true;
            mc.gui.hud.getChat().addClientSystemMessage(Component.literal("GenX Client: press ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(Input.name(cs.menuKey.code())).withStyle(ChatFormatting.GREEN))
                .append(Component.literal(" to open the mod menu.").withStyle(ChatFormatting.GRAY)));
        }
        if (saveCountdown > 0 && --saveCountdown == 0) ConfigStore.save();
        Audit.tick(mc);
    }

    /** Draws every enabled HUD mod after the vanilla HUD. */
    public static void renderHud(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.hud.isHidden() || mc.player == null) return;
        if (mc.gui.screen() instanceof HudEditorScreen) return;   // the editor draws its own previews
        int w = g.guiWidth(), h = g.guiHeight();
        try {
            com.genxworld.client.modules.WorldMods.Waypoints wp = Modules.get(com.genxworld.client.modules.WorldMods.Waypoints.class);
            if (wp != null && wp.isEnabled()) wp.renderLabels(g);
        } catch (Throwable t) { /* never break the HUD */ }
        com.genxworld.client.module.HudLayout.arrange(w, h);
        for (HudModule m : Modules.hud()) {
            if (!m.isEnabled()) continue;
            try { m.render(g, w, h, false); } catch (Throwable t) { /* a broken element must never break the HUD */ }
        }
    }

    /** Debounced config save (settings change often while dragging sliders). */
    public static void markDirty() { saveCountdown = 30; }
}
