package com.genxworld.client.modules;

import com.genxworld.client.module.Category;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Modules;
import com.genxworld.client.module.Setting;
import com.genxworld.client.util.Input;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import com.mojang.blaze3d.platform.InputConstants;

/** Camera / rendering tweaks. Hooks live in the mixin package. */
public final class VisualModules {
    private VisualModules() {}

    public static void register() {
        Modules.register(new Fullbright());
        Modules.register(new Zoom());
        Modules.register(new Crosshair());
        Modules.register(new NoHurtCam());
    }

    /** Max brightness. Read by OptionInstanceMixin (gamma), never written to options.txt. */
    public static final class Fullbright extends Module {
        /** True while options are being saved, so the real gamma value is written. */
        public static volatile boolean saving;
        private static volatile boolean on;
        public Fullbright() { super("fullbright", "Fullbright", Category.VISUAL, "☼", "See clearly in caves and at night.", false); }
        /** Hot path (read on every gamma lookup) — just a field read. */
        public static boolean active() { return on && !saving; }
        @Override public void onEnable() { on = true; }
        @Override public void onDisable() { on = false; }
    }

    public static final class Zoom extends Module {
        final Setting.Key key = add(new Setting.Key("Zoom key", InputConstants.KEY_C));
        final Setting.Int factor = add(new Setting.Int("Zoom amount", 4, 2, 12, 1, "x"));
        final Setting.Bool smooth = add(new Setting.Bool("Smooth camera while zoomed", true));
        private boolean changedSmooth;
        public Zoom() { super("zoom", "Zoom", Category.VISUAL, "Z+", "Hold the zoom key (C) to zoom in like a spyglass.", true); }

        public boolean zooming() {
            Minecraft mc = Minecraft.getInstance();
            return isEnabled() && mc.gui.screen() == null && Input.keyDown(key.code());
        }

        /** Multiplier applied to the field of view each frame. */
        public static float fovMultiplier() {
            Zoom z = Modules.get(Zoom.class);
            return z != null && z.zooming() ? 1f / z.factor.v() : 1f;
        }

        @Override public void onTick(Minecraft mc) {
            boolean want = zooming() && smooth.on();
            if (want && !mc.options.smoothCamera) { mc.options.smoothCamera = true; changedSmooth = true; }
            else if (!want && changedSmooth) { mc.options.smoothCamera = false; changedSmooth = false; }
        }
        @Override public void onDisable() { if (changedSmooth) { Minecraft.getInstance().options.smoothCamera = false; changedSmooth = false; } }
    }

    public static final class Crosshair extends Module {
        final Setting.Choice style = add(new Setting.Choice("Style", 0, "Plus", "Plus + dot", "Dot", "Square", "T-shape"));
        final Setting.Int size = add(new Setting.Int("Size", 5, 1, 15, 1, "px"));
        final Setting.Int gap = add(new Setting.Int("Gap", 2, 0, 10, 1, "px"));
        final Setting.Int thickness = add(new Setting.Int("Thickness", 1, 1, 4, 1, "px"));
        final Setting.Color color = add(new Setting.Color("Colour", 1));
        final Setting.Bool outline = add(new Setting.Bool("Black outline", true));
        public Crosshair() { super("crosshair", "Custom Crosshair", Category.VISUAL, "+", "Replace the crosshair with your own shape and colour.", false); }

        public void extractRenderState(GuiGraphicsExtractor g, int sw, int sh) {
            int cx = sw / 2, cy = sh / 2, s = size.v(), gp = gap.v(), t = thickness.v();
            int c = color.argb(), half = t / 2;
            int st = style.index();
            if (st == 0 || st == 1 || st == 4) {
                if (st != 4) bar(g, cx - half, cy - gp - s, t, s, c);         // up
                bar(g, cx - half, cy + gp + (t % 2 == 0 ? 0 : 1), t, s, c);  // down
                bar(g, cx - gp - s, cy - half, s, t, c);                     // left
                bar(g, cx + gp + (t % 2 == 0 ? 0 : 1), cy - half, s, t, c);  // right
            }
            if (st == 1 || st == 2) bar(g, cx - half, cy - half, Math.max(t, 2), Math.max(t, 2), c);
            if (st == 3) {
                int r = gp + s;
                bar(g, cx - r, cy - r, 2 * r + 1, t, c); bar(g, cx - r, cy + r + 1 - t, 2 * r + 1, t, c);
                bar(g, cx - r, cy - r, t, 2 * r + 1, c); bar(g, cx + r + 1 - t, cy - r, t, 2 * r + 1, c);
            }
        }

        private void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
            if (outline.on()) g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xC0000000);
            g.fill(x, y, x + w, y + h, c);
        }
    }

    public static final class NoHurtCam extends Module {
        public NoHurtCam() { super("no_hurt_cam", "No Hurt Camera", Category.VISUAL, "≈", "Stops the screen shaking when you take damage.", false); }
    }
}
