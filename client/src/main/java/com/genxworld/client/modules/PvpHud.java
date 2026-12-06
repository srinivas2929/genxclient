package com.genxworld.client.modules;

import com.genxworld.client.module.Category;
import com.genxworld.client.module.HudModule;
import com.genxworld.client.module.Modules;
import com.genxworld.client.module.Setting;
import com.genxworld.client.ui.HudDraw;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayDeque;
import java.util.Deque;

/** Mouse strokes (keystrokes + clicks) and the combo counter. */
public final class PvpHud {
    private PvpHud() {}

    static Minecraft mc() { return Minecraft.getInstance(); }

    /** Samples the attack/use keys every frame so clicks per second stay accurate at high click speeds. */
    public static final class Clicks {
        private static final Deque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
        private static boolean lPrev, rPrev;
        private Clicks() {}
        public static void sampleFrame() {
            Minecraft mc = mc();
            if (mc.options == null) return;
            boolean l = mc.options.keyAttack.isDown(), r = mc.options.keyUse.isDown();
            long now = System.currentTimeMillis();
            if (l && !lPrev) left.add(now);
            if (r && !rPrev) right.add(now);
            lPrev = l; rPrev = r;
            while (!left.isEmpty() && now - left.peekFirst() > 1000) left.pollFirst();
            while (!right.isEmpty() && now - right.peekFirst() > 1000) right.pollFirst();
        }
        public static int left() { return left.size(); }
        public static int right() { return right.size(); }
    }

    // ================================================================== Mouse strokes

    public static final class MouseStrokes extends HudModule {
        final Setting.Bool keys = add(new Setting.Bool("Show W A S D", true).help("Shows your movement keys."));
        final Setting.Bool mouse = add(new Setting.Bool("Show mouse buttons", true).help("Shows your left and right mouse buttons."));
        final Setting.Bool cps = add(new Setting.Bool("Clicks per second", true).<Setting.Bool>showIf(mouse::on).help("Shows how many times you click each second on the mouse buttons."));
        final Setting.Bool space = add(new Setting.Bool("Show space bar", true).help("Shows the jump key."));
        final Setting.Bool sneak = add(new Setting.Bool("Show sneak and sprint", false).help("Adds the sneak and sprint keys."));
        final Setting.Num keySize = add(new Setting.Num("Key size", 22, 14, 34, 1, "px").help("How big each key box is."));
        final Setting.Num gap = add(new Setting.Num("Gap", 2, 0, 6, 1, "px").help("Space between the keys."));
        final Setting.Color pressedColor = add(new Setting.Color("Pressed colour", 0xD9FFFFFF).help("Colour of a key while you hold it down."));
        final Setting.Color pressedText = add(new Setting.Color("Pressed text colour", 0xFF0B0D0C, false).help("Text colour on a pressed key."));
        final Setting.Num fade = add(new Setting.Num("Fade speed", 8, 0, 20, 1, "").help("How fast a key fades back after you let go. 0 = no fading."));
        private final float[] glow = new float[10];
        private long lastFrame = System.nanoTime();

        public MouseStrokes() {
            super("mouse_strokes", "Mouse Strokes", Category.PVP, "WASD", "Shows the keys and mouse buttons you press, with clicks per second. Great for recording PvP.", true, 0.0, 0.62);
        }

        private float glowOf(int i, boolean down, float dt) {
            float target = down ? 1 : 0;
            if (down || fade.i() == 0) glow[i] = target;
            else glow[i] = Math.max(0, glow[i] - dt * fade.f());
            return glow[i];
        }

        private void key(GuiGraphicsExtractor g, HudDraw d, int i, int x, int y, int w, int h, String label, String sub, boolean down, float dt) {
            float t = glowOf(i, down, dt);
            int bg = background.on() ? backgroundColor.argb() : 0x00000000;
            int c = mix(bg, pressedColor.argb(), t);
            g.fill(x, y, x + w, y + h, c);
            int tc = mix(d.color(), pressedText.argb(), t);
            int tw = d.width(label);
            int ty = sub == null ? y + (h - 8) / 2 : y + h / 2 - 8;
            g.text(d.font, label, x + (w - tw) / 2, ty, tc, textShadow.on() && t < 0.5f);
            if (sub != null) {
                var pose = g.pose();
                pose.pushMatrix();
                pose.translate(x + w / 2f, y + h / 2f + 1);
                pose.scale(0.6f, 0.6f);
                g.text(d.font, sub, -d.width(sub) / 2, 0, tc, false);
                pose.popMatrix();
            }
        }

        private static int mix(int a, int b, float t) {
            int aa = a >>> 24, ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
            int ba = b >>> 24, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
            return Math.round(aa + (ba - aa) * t) << 24 | Math.round(ar + (br - ar) * t) << 16 | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
        }

        @Override protected int[] draw(GuiGraphicsExtractor g, HudDraw d, boolean preview) {
            long now = System.nanoTime();
            float dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
            lastFrame = now;
            var o = mc().options;
            int k = keySize.i(), gp = gap.i(), row = 0, width = 3 * k + 2 * gp;
            if (keys.on()) {
                key(g, d, 0, k + gp, 0, k, k, name(o.keyUp, "W"), null, o.keyUp.isDown(), dt);
                row += k + gp;
                key(g, d, 1, 0, row, k, k, name(o.keyLeft, "A"), null, o.keyLeft.isDown(), dt);
                key(g, d, 2, k + gp, row, k, k, name(o.keyDown, "S"), null, o.keyDown.isDown(), dt);
                key(g, d, 3, 2 * (k + gp), row, k, k, name(o.keyRight, "D"), null, o.keyRight.isDown(), dt);
                row += k + gp;
            }
            if (mouse.on()) {
                int hw = (width - gp) / 2;
                key(g, d, 4, 0, row, hw, k, "LMB", cps.on() ? Clicks.left() + " CPS" : null, o.keyAttack.isDown(), dt);
                key(g, d, 5, hw + gp, row, width - hw - gp, k, "RMB", cps.on() ? Clicks.right() + " CPS" : null, o.keyUse.isDown(), dt);
                row += k + gp;
            }
            if (sneak.on()) {
                int hw = (width - gp) / 2;
                key(g, d, 6, 0, row, hw, k * 2 / 3, "Sneak", null, o.keyShift.isDown(), dt);
                key(g, d, 7, hw + gp, row, width - hw - gp, k * 2 / 3, "Sprint", null, o.keySprint.isDown(), dt);
                row += k * 2 / 3 + gp;
            }
            if (space.on()) {
                int sh = Math.max(9, k / 2);
                float t = glowOf(8, o.keyJump.isDown(), dt);
                int bg = background.on() ? backgroundColor.argb() : 0;
                g.fill(0, row, width, row + sh, mix(bg, pressedColor.argb(), t));
                int tc = mix(d.color(), pressedText.argb(), t);
                g.fill(width / 2 - 8, row + sh / 2, width / 2 + 8, row + sh / 2 + 1, tc);
                row += sh + gp;
            }
            if (row == 0) return null;
            return new int[]{width, row - gp};
        }

        private static String name(KeyMapping km, String fallback) {
            String s = km.getTranslatedKeyMessage().getString();
            return s.length() <= 3 ? s.toUpperCase() : fallback;
        }
    }

    // ================================================================== Combo counter

    public static final class ComboCounter extends HudModule {
        final Setting.Num resetAfter = add(new Setting.Num("Reset after", 3.0, 1.0, 6.0, 0.5, 1, " s").help("The combo ends if you do not land a hit for this long."));
        final Setting.Bool resetOnHurt = add(new Setting.Bool("Reset when you get hit", true).help("Your combo ends as soon as someone hits you."));
        final Setting.Bool playersOnly = add(new Setting.Bool("Count players only", false).help("Only hits on other players count, not mobs."));
        final Setting.Bool hideZero = add(new Setting.Bool("Hide when 0", true).help("Hides the counter while you have no combo."));
        final Setting.Text format = add(new Setting.Text("Text", "{n} Combo", 24).help("What is shown. {n} is replaced by the number of hits."));

        private static int combo;
        private static long lastHit;
        private static Entity pendingTarget;
        private static long pendingAt;
        private static int lastHurtTime;

        public ComboCounter() {
            super("combo_counter", "Combo Counter", Category.PVP, "x3", "Counts how many hits in a row you land before the other player hits you back.", false, 0.5, 0.62);
        }

        /** Called when the player attacks an entity (MultiPlayerGameMode hook). */
        public static void onAttack(Player attacker, Entity target) {
            ComboCounter c = Modules.get(ComboCounter.class);
            if (c == null || !c.isEnabled()) return;
            if (c.playersOnly.on() && !(target instanceof Player)) return;
            pendingTarget = target;
            pendingAt = System.currentTimeMillis();
        }

        @Override public void onTick(Minecraft mc) {
            LocalPlayer p = mc.player;
            if (p == null) { combo = 0; return; }
            long now = System.currentTimeMillis();
            // a hit only counts once the target actually shows the "hurt" flash
            if (pendingTarget instanceof LivingEntity le && now - pendingAt < 500) {
                if (le.hurtTime > 0 && le.hurtTime >= le.hurtDuration - 2) {
                    combo++; lastHit = now; pendingTarget = null;
                }
            } else pendingTarget = null;
            if (resetOnHurt.on() && p.hurtTime > lastHurtTime && p.hurtTime > 0) combo = 0;
            lastHurtTime = p.hurtTime;
            if (combo > 0 && now - lastHit > resetAfter.v() * 1000) combo = 0;
        }

        @Override protected int[] draw(GuiGraphicsExtractor g, HudDraw d, boolean preview) {
            int n = combo;
            if (n == 0) {
                if (preview) n = 3;
                else if (hideZero.on()) return null;
            }
            return d.textBox(format.get().replace("{n}", String.valueOf(n)));
        }
    }
}
