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
            mc.gui.hud.getChat().addClientSystemMessage(Component.literal("Press ").withStyle(ChatFormatting.GRAY)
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
            com.genxworld.client.modules.Waypoints wp = Modules.get(com.genxworld.client.modules.Waypoints.class);
            if (wp != null && wp.isEnabled()) wp.renderLabels(g);
        } catch (Throwable t) { /* never break the HUD */ }
        prewarmGlyphs(g, mc);
        com.genxworld.client.module.HudLayout.arrange(w, h);
        for (HudModule m : Modules.hud()) {
            if (!m.isEnabled()) continue;
            try { m.render(g, w, h, false); } catch (Throwable t) { /* a broken element must never break the HUD */ }
        }
    }

    private static int prewarmFrames;
    private static final String[] PREWARM = {
        " !\"#$%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_`abcdefghijklmnopqrstuvwxyz{|}~",
        "\u00A1\u00A2\u00A3\u00A7\u00A9\u00AB\u00AE\u00B0\u00B1\u00B2\u00B3\u00B7\u00BB\u00BF\u00D7\u00F7\u00C0\u00C9\u00D6\u00DC\u00E0\u00E9\u00F1\u00F6\u00FC",
        "\u1D00\u0299\u1D04\u1D05\u1D07\uA730\u0262\u029C\u026A\u1D0A\u1D0B\u029F\u1D0D\u0274\u1D0F\u1D18\u01EB\u0280\uA731\u1D1B\u1D1C\u1D20\u1D21\u028F\u1D22",
        "\u2022\u2023\u2026\u2190\u2191\u2192\u2193\u2196\u2197\u2198\u2199\u21E8\u2588\u2591\u2592\u25A0\u25A1\u25B6\u25C0\u25CF\u25CB\u25C6\u25C7\u2605\u2606\u2660\u2663\u2665\u2666\u2694\u2714\u2716\u2718\u2726\u272A\u2764\u27A4\u2B50"
    };

    /**
     * Fancy chat symbols (small caps, hearts, arrows, stars) are turned into textures the first
     * time they appear, which can cause a hitch when a chat message arrives. Drawing them once,
     * invisibly, right after joining does that work up front.
     */
    private static void prewarmGlyphs(GuiGraphicsExtractor g, Minecraft mc) {
        if (prewarmFrames >= PREWARM.length) return;
        try { g.text(mc.font, PREWARM[prewarmFrames], 0, 0, 0x02FFFFFF, false); } catch (Throwable ignored) {}
        prewarmFrames++;
    }

    /** Debounced config save (settings change often while dragging sliders). */
    public static void markDirty() { saveCountdown = 30; }
}
