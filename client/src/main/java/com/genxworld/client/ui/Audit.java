package com.genxworld.client.ui;

import com.genxworld.client.GenXClient;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Modules;
import com.genxworld.client.modules.HudModules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import org.spongepowered.asm.mixin.MixinEnvironment;

/**
 * Self-test used by CI only (-Dgenxclient.audit=true): forces every mixin to apply,
 * walks through the GenX screens so CI can screenshot them, then quits.
 * Prints GENX-AUDIT lines that the workflow checks.
 */
public final class Audit {
    private static final boolean ENABLED = Boolean.getBoolean("genxclient.audit");
    private static int ticks = -1;
    private static boolean failed;
    private static TitleScreen title;

    private Audit() {}

    public static void onTitleShown() {
        if (ENABLED && ticks < 0) {
            ticks = 0;
            title = new TitleScreen();
            GenXClient.LOG.info("GENX-AUDIT title screen reached");
        }
    }

    private static void step(String name, Runnable r) {
        try { r.run(); GenXClient.LOG.info("GENX-AUDIT ok {}", name); }
        catch (Throwable t) { failed = true; GenXClient.LOG.error("GENX-AUDIT FAIL {}", name, t); }
    }

    public static void tick(Minecraft mc) {
        if (!ENABLED || ticks < 0) return;
        ticks++;
        switch (ticks) {
            case 60 -> step("mixin audit", () -> MixinEnvironment.getCurrentEnvironment().audit());
            case 80 -> step("mod menu", () -> mc.gui.setScreen(new ModMenuScreen(title)));
            case 130 -> step("mod settings page", () -> mc.gui.setScreen(new ModMenuScreen(title).openSettings(Modules.get(HudModules.Keystrokes.class))));
            case 180 -> step("hud editor", () -> {
                for (Module m : Modules.all()) if (m instanceof com.genxworld.client.module.HudModule) m.setEnabled(true);
                mc.gui.setScreen(new HudEditorScreen(title));
            });
            case 230 -> step("multiplayer redirect", () -> {
                mc.gui.setScreen(new JoinMultiplayerScreen(title));
                if (!(mc.gui.screen() instanceof ServersScreen)) throw new IllegalStateException("not redirected: " + mc.gui.screen());
            });
            case 300 -> step("pause menu", () -> mc.gui.setScreen(new PauseScreen(true)));
            case 350 -> {
                GenXClient.LOG.info("GENX-AUDIT RESULT {}", failed ? "FAILED" : "PASSED");
                mc.stop();
            }
            default -> {}
        }
    }
}
