package com.genxworld.client.ui;

import com.genxworld.client.GenXClient;
import com.genxworld.client.module.HudModule;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Modules;
import com.genxworld.client.modules.HudModules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import org.spongepowered.asm.mixin.MixinEnvironment;

/**
 * Self-test used by CI only (-Dgenxclient.audit=true). Driven from the client tick:
 * waits for the title screen, forces every mixin to apply, opens each GenX screen,
 * takes an in-game screenshot of it, then quits. Prints GENX-AUDIT lines that the
 * workflow checks. Does nothing in normal play.
 */
public final class Audit {
    private static final boolean ENABLED = Boolean.getBoolean("genxclient.audit");
    private static long totalTicks;
    private static int ticks = -1;
    private static boolean failed, titleHookSeen;
    private static TitleScreen title;

    private Audit() {}

    /** Called by TitleScreenMixin: proves that mixin applied. */
    public static void onTitleShown() {
        if (ENABLED && !titleHookSeen) {
            titleHookSeen = true;
            GenXClient.LOG.info("GENX-AUDIT title screen hook fired");
        }
    }

    private static void step(String name, Runnable r) {
        try { r.run(); GenXClient.LOG.info("GENX-AUDIT ok {}", name); }
        catch (Throwable t) { failed = true; GenXClient.LOG.error("GENX-AUDIT FAIL {}", name, t); }
    }

    private static void shot(Minecraft mc, String name) {
        try { Screenshot.grab(mc, false); GenXClient.LOG.info("GENX-AUDIT screenshot {}", name); }
        catch (Throwable t) { GenXClient.LOG.warn("GENX-AUDIT screenshot {} failed: {}", name, t.toString()); }
    }

    public static void tick(Minecraft mc) {
        if (!ENABLED) return;
        totalTicks++;
        Screen current = mc.gui.screen();
        if (totalTicks % 100 == 0) {
            GenXClient.LOG.info("GENX-AUDIT heartbeat tick={} screen={} fps={}", totalTicks,
                current == null ? "none" : current.getClass().getSimpleName(), mc.getFps());
        }
        if (ticks < 0) {
            if (current instanceof TitleScreen t) {
                ticks = 0;
                title = t;
                GenXClient.LOG.info("GENX-AUDIT title screen reached at tick {}", totalTicks);
            } else if (current != null && totalTicks > 60 && totalTicks % 40 == 0) {
                // fresh install: skip first-launch screens (accessibility onboarding etc.)
                GenXClient.LOG.info("GENX-AUDIT skipping first-launch screen {}", current.getClass().getSimpleName());
                mc.gui.setScreen(new TitleScreen());
            } else if (totalTicks > 6000) {   // 5 minutes of ticks without a title screen
                GenXClient.LOG.info("GENX-AUDIT RESULT FAILED (title screen never reached)");
                mc.stop();
            }
            return;
        }
        ticks++;
        switch (ticks) {
            case 40 -> shot(mc, "title");
            case 60 -> step("mixin audit", () -> MixinEnvironment.getCurrentEnvironment().audit());
            case 70 -> step("title hook", () -> { if (!titleHookSeen) throw new IllegalStateException("TitleScreenMixin did not run"); });
            case 80 -> step("mod menu", () -> mc.gui.setScreen(new ModMenuScreen(title)));
            case 120 -> shot(mc, "mod-menu");
            case 130 -> step("mod settings page", () -> mc.gui.setScreen(new ModMenuScreen(title).openSettings(Modules.get(HudModules.Keystrokes.class))));
            case 170 -> shot(mc, "mod-settings");
            case 180 -> step("hud editor", () -> {
                for (Module m : Modules.all()) if (m instanceof HudModule) m.setEnabled(true);
                mc.gui.setScreen(new HudEditorScreen(title));
            });
            case 220 -> shot(mc, "hud-editor");
            case 230 -> step("multiplayer redirect", () -> {
                mc.gui.setScreen(new JoinMultiplayerScreen(title));
                if (!(mc.gui.screen() instanceof ServersScreen)) throw new IllegalStateException("not redirected: " + mc.gui.screen());
            });
            case 270 -> shot(mc, "servers");
            // Vanilla's pause menu needs a player in a world, which the title-screen run does not
            // have; PauseScreenMixin is still verified by the mixin audit above.
            case 300 -> {
                if (mc.player != null) step("pause menu", () -> mc.gui.setScreen(new PauseScreen(true)));
                else GenXClient.LOG.info("GENX-AUDIT skip pause menu (needs a loaded world; mixin verified by audit)");
            }
            case 340 -> { if (mc.player != null) shot(mc, "pause"); }
            case 360 -> {
                GenXClient.LOG.info("GENX-AUDIT RESULT {}", failed ? "FAILED" : "PASSED");
                mc.stop();
            }
            default -> {}
        }
    }
}
