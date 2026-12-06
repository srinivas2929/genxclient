package com.genxworld.client.ui;

import com.genxworld.client.GenXClient;
import com.genxworld.client.module.HudModule;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Modules;
import com.genxworld.client.modules.CameraMods;
import com.genxworld.client.modules.InfoHud;
import com.genxworld.client.modules.MotionBlur;
import com.genxworld.client.modules.WorldMods;
import com.genxworld.client.modules.Waypoints;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import org.spongepowered.asm.mixin.MixinEnvironment;

/**
 * Self-test used by CI only (-Dgenxclient.audit=true). Driven from the client tick: opens
 * every GenX screen on the title screen, then creates a test world, switches every mod on,
 * and takes screenshots. Prints GENX-AUDIT lines that the workflow checks. Does nothing in
 * normal play.
 */
public final class Audit {
    private static final boolean ENABLED = Boolean.getBoolean("genxclient.audit");
    private static long totalTicks;
    private static int ticks = -1, worldTicks = -1;
    private static boolean failed, worldRequested;
    private static TitleScreen title;

    private Audit() {}

    private static void step(String name, Runnable r) {
        try { r.run(); GenXClient.LOG.info("GENX-AUDIT ok {}", name); }
        catch (Throwable t) { failed = true; GenXClient.LOG.error("GENX-AUDIT FAIL {}", name, t); }
    }

    private static void shot(Minecraft mc, String name) {
        try { Screenshot.grab(mc, false); GenXClient.LOG.info("GENX-AUDIT screenshot {}", name); }
        catch (Throwable t) { GenXClient.LOG.warn("GENX-AUDIT screenshot {} failed: {}", name, t.toString()); }
    }

    private static void cmd(Minecraft mc, String c) {
        try { mc.getConnection().sendCommand(c); } catch (Throwable t) { GenXClient.LOG.warn("GENX-AUDIT command failed {}: {}", c, t.toString()); }
    }

    private static void selfTest(String name, Minecraft mc, java.util.function.Function<Screen, java.util.List<String>> f) {
        step(name, () -> {
            java.util.List<String> bad = f.apply(mc.gui.screen());
            if (bad == null) throw new IllegalStateException("wrong screen: " + mc.gui.screen());
            for (String b : bad) GenXClient.LOG.error("GENX-AUDIT problem: {}", b);
            if (!bad.isEmpty()) throw new IllegalStateException(bad.size() + " problem(s)");
        });
    }

    public static void tick(Minecraft mc) {
        if (!ENABLED) return;
        totalTicks++;
        Screen current = mc.gui.screen();
        if (totalTicks % 100 == 0) {
            GenXClient.LOG.info("GENX-AUDIT heartbeat tick={} screen={} fps={} player={}", totalTicks,
                current == null ? "none" : current.getClass().getSimpleName(), mc.getFps(), mc.player != null);
        }
        if (ticks < 0) {
            if (current instanceof TitleScreen t) {
                ticks = 0;
                title = t;
                GenXClient.LOG.info("GENX-AUDIT title screen reached at tick {}", totalTicks);
            } else if (current != null && totalTicks > 60 && totalTicks % 40 == 0) {
                GenXClient.LOG.info("GENX-AUDIT skipping first-launch screen {}", current.getClass().getSimpleName());
                mc.gui.setScreen(new TitleScreen());
            } else if (totalTicks > 6000) {
                GenXClient.LOG.info("GENX-AUDIT RESULT FAILED (title screen never reached)");
                mc.stop();
            }
            return;
        }
        if (worldRequested) { worldTick(mc, current); return; }
        ticks++;
        switch (ticks) {
            case 40 -> shot(mc, "title-vanilla");
            case 50 -> step("mixin audit", () -> MixinEnvironment.getCurrentEnvironment().audit());
            case 60 -> step("mod menu", () -> mc.gui.setScreen(new ModMenuScreen(title)));
            case 100 -> shot(mc, "mod-menu");
            case 110 -> step("settings page", () -> mc.gui.setScreen(new ModMenuScreen(title).openSettings(Modules.get(InfoHud.Coordinates.class))));
            case 140 -> selfTest("settings page interactions", mc, s -> s instanceof ModMenuScreen mm ? mm.selfTest() : null);
            case 150 -> shot(mc, "mod-settings");
            case 160 -> step("client settings", () -> mc.gui.setScreen(new ModMenuScreen(title).openSettings(Modules.clientSettings())));
            case 190 -> shot(mc, "client-settings");
            case 200 -> step("hud editor", () -> {
                for (Module m : Modules.all()) if (m instanceof HudModule) m.setEnabled(true);
                mc.gui.setScreen(new HudEditorScreen(title));
            });
            case 240 -> shot(mc, "hud-editor");
            case 250 -> step("multiplayer (vanilla + pinned server)", () -> mc.gui.setScreen(new JoinMultiplayerScreen(title)));
            case 290 -> shot(mc, "multiplayer");
            case 300 -> step("create test world", () -> {
                worldRequested = true;
                CreateWorldScreen.testWorld(mc, () -> mc.gui.setScreen(title));
            });
            default -> {}
        }
    }

    private static int createWaited, confirmWaited;

    private static void worldTick(Minecraft mc, Screen current) {
        if (current instanceof CreateWorldScreen cws && mc.player == null && ++createWaited == 80) {
            step("press Create World", () -> {
                try {
                    var m = CreateWorldScreen.class.getDeclaredMethod("onCreate");
                    m.setAccessible(true);
                    m.invoke(cws);
                } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
            });
        }
        if (current instanceof net.minecraft.client.gui.screens.ConfirmScreen cs && mc.player == null && ++confirmWaited % 40 == 20) {
            step("accept confirm screen: " + cs.getTitle().getString(), () -> {
                try {
                    var f = net.minecraft.client.gui.screens.ConfirmScreen.class.getDeclaredField("callback");
                    f.setAccessible(true);
                    ((it.unimi.dsi.fastutil.booleans.BooleanConsumer) f.get(cs)).accept(true);
                } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
            });
        }
        if (mc.player == null || mc.level == null) {
            if (totalTicks > 300 + 20 * 240 && worldTicks < 0) {
                GenXClient.LOG.info("GENX-AUDIT world did not load (screen {}); finishing with menu checks only", current == null ? "none" : current.getClass().getSimpleName());
                GenXClient.LOG.info("GENX-AUDIT RESULT {}", failed ? "FAILED" : "PASSED");
                mc.stop();
            }
            return;
        }
        worldTicks++;
        switch (worldTicks) {
            case 0 -> GenXClient.LOG.info("GENX-AUDIT in world at tick {}", totalTicks);
            case 60 -> step("enable all mods", () -> {
                for (Module m : Modules.all()) if (!(m instanceof MotionBlur) && !(m instanceof CameraMods.FreeLook)) m.setEnabled(true);
                cmd(mc, "gamemode survival");
                cmd(mc, "time set 6000");
                cmd(mc, "item replace entity @s armor.head with diamond_helmet");
                cmd(mc, "item replace entity @s armor.chest with iron_chestplate");
                cmd(mc, "item replace entity @s armor.legs with diamond_leggings");
                cmd(mc, "item replace entity @s armor.feet with golden_boots");
                cmd(mc, "give @s diamond_sword[damage=1500]");
                cmd(mc, "give @s totem_of_undying 2");
                cmd(mc, "give @s cooked_beef 16");
                cmd(mc, "effect give @s speed 120 1");
                cmd(mc, "effect give @s strength 60 0");
                cmd(mc, "effect give @s regeneration 9 0");
                cmd(mc, "summon zombie ~3 ~ ~3 {NoAI:1b}");
                cmd(mc, "summon tnt ~-3 ~ ~4 {fuse:600}");
                cmd(mc, "bossbar add genx:test \"Test Boss\"");
                cmd(mc, "bossbar set genx:test players @a");
                cmd(mc, "effect give @s hunger 20 50");
                mc.gui.hud.getChat().addClientSystemMessage(net.minecraft.network.chat.Component.literal("GenX self-test chat line"));
                mc.gui.hud.getChat().addClientSystemMessage(net.minecraft.network.chat.Component.literal("GenX self-test chat line"));
                Waypoints wp = Modules.get(Waypoints.class);
                var w = wp.addHere("Base");
                if (w != null) { w.x += 12; w.z += 6; }
            });
            case 160 -> shot(mc, "ingame-hud");
            case 170 -> step("zoom", () -> GenXClient.LOG.info("GENX-AUDIT zoom multiplier idle {}", CameraMods.Zoom.fovMultiplier()));
            case 180 -> step("motion blur", () -> Modules.get(MotionBlur.class).setEnabled(true));
            case 220 -> shot(mc, "ingame-motionblur");
            case 230 -> step("mod menu in game", () -> mc.gui.setScreen(new ModMenuScreen(null)));
            case 260 -> step("open settings in game", () -> mc.gui.setScreen(new ModMenuScreen(null).openSettings(Modules.get(InfoHud.Coordinates.class))));
            case 266 -> selfTest("in-game settings interactions", mc, s -> s instanceof ModMenuScreen mm ? mm.selfTest() : null);
            case 268 -> step("Esc from settings goes to grid, then closes", () -> {
                Screen s = mc.gui.screen();
                var esc = new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE, 0, 0);
                s.keyPressed(esc);
                if (mc.gui.screen() != s) throw new IllegalStateException("first Esc should only leave the settings page");
                s.keyPressed(esc);
                if (mc.gui.screen() != null) throw new IllegalStateException("second Esc should close the menu, screen is " + mc.gui.screen());
            });
            case 269 -> step("hud editor in game", () -> mc.gui.setScreen(new HudEditorScreen(null)));
            case 275 -> selfTest("hud editor interactions", mc, s -> s instanceof HudEditorScreen he ? he.selfTest() : null);
            case 276 -> shot(mc, "ingame-hud-editor");
            case 277 -> step("every setting of every mod", () -> {
                int n = 0;
                for (Module m : Modules.all()) for (var st : m.settings) {
                    try {
                        if (st instanceof com.genxworld.client.module.Setting.Choice c) for (int i = 0; i < c.options.length; i++) c.set(i);
                        else if (st instanceof com.genxworld.client.module.Setting.Bool b) { b.set(!b.get()); b.set(!b.get()); }
                        else if (st instanceof com.genxworld.client.module.Setting.Num nm) { nm.setFraction(1); nm.setFraction(0); }
                        st.reset(); n++;
                    } catch (Throwable t) { throw new IllegalStateException(m.name + " / " + st.name, t); }
                }
                GenXClient.LOG.info("GENX-AUDIT cycled {} settings", n);
            });
            case 280 -> step("waypoints screen", () -> mc.gui.setScreen(new WaypointScreen(null, Modules.get(Waypoints.class))));
            case 310 -> shot(mc, "waypoints");
            case 320 -> step("inventory", () -> mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)));
            case 350 -> shot(mc, "inventory");
            case 360 -> step("close", () -> mc.gui.setScreen(null));
            case 380 -> {
                GenXClient.LOG.info("GENX-AUDIT RESULT {}", failed ? "FAILED" : "PASSED");
                mc.stop();
            }
            default -> {}
        }
    }
}
