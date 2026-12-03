package com.genxworld.client.modules;

import com.genxworld.client.module.HudModule;
import com.genxworld.client.module.Modules;
import com.genxworld.client.module.Setting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Information HUD elements. */
public final class HudModules {
    private HudModules() {}

    public static void register() {
        Modules.register(new Fps());
        Modules.register(new Cps());
        Modules.register(new Keystrokes());
        Modules.register(new Ping());
        Modules.register(new Coordinates());
        Modules.register(new ArmorStatus());
        Modules.register(new PotionEffects());
    }

    static Minecraft mc() { return Minecraft.getInstance(); }

    // ---------------------------------------------------------------- simple text HUDs

    public static final class Fps extends HudModule {
        public Fps() { super("fps", "FPS", "60", "Shows your frames per second.", true, 0.005, 0.008); }
        @Override protected int[] draw(GuiGraphicsExtractor g, Font f, boolean preview) { return textBox(g, f, mc().getFps() + " FPS"); }
    }

    public static final class Ping extends HudModule {
        public Ping() { super("ping", "Ping", "ms", "Shows your connection latency to the server.", false, 0.005, 0.088); }
        @Override protected int[] draw(GuiGraphicsExtractor g, Font f, boolean preview) {
            Minecraft mc = mc();
            if (mc.player == null || mc.getConnection() == null) return preview ? textBox(g, f, "42 ms") : null;
            PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            if (info == null) return preview ? textBox(g, f, "42 ms") : null;
            return textBox(g, f, info.getLatency() + " ms");
        }
    }

    public static final class Coordinates extends HudModule {
        final Setting.Bool showNether = add(new Setting.Bool("Nether/Overworld conversion", false));
        final Setting.Bool facing = add(new Setting.Bool("Show facing direction", true));
        public Coordinates() { super("coordinates", "Coordinates", "XYZ", "Shows your X / Y / Z position.", false, 0.005, 0.128); }
        @Override protected int[] draw(GuiGraphicsExtractor g, Font f, boolean preview) {
            LocalPlayer p = mc().player;
            if (p == null) return preview ? textBox(g, f, "XYZ 120 64 -340") : null;
            String s = String.format("XYZ %d %d %d", p.getBlockX(), p.getBlockY(), p.getBlockZ());
            if (showNether.on()) s += String.format("  (%d %d)", p.getBlockX() / 8, p.getBlockZ() / 8);
            if (facing.on()) {
                float yaw = ((p.getYRot() % 360) + 360) % 360;
                String[] names = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
                s += "  " + names[Math.round(yaw / 45f) % 8];
            }
            return textBox(g, f, s);
        }
    }

    // ---------------------------------------------------------------- input-driven HUDs

    /** Samples mouse buttons every rendered frame so CPS stays accurate at high click rates. */
    public static final class Clicks {
        private static final Deque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
        private static boolean lPrev, rPrev;
        private Clicks() {}
        public static void sampleFrame() {
            Minecraft mc = mc();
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

    public static final class Cps extends HudModule {
        final Setting.Bool showRight = add(new Setting.Bool("Show right clicks", true));
        public Cps() { super("cps", "CPS", "CPS", "Clicks per second for left and right mouse buttons.", true, 0.005, 0.048); }
        @Override protected int[] draw(GuiGraphicsExtractor g, Font f, boolean preview) {
            return textBox(g, f, showRight.on() ? Clicks.left() + " | " + Clicks.right() + " CPS" : Clicks.left() + " CPS");
        }
    }

    public static final class Keystrokes extends HudModule {
        final Setting.Bool mouse = add(new Setting.Bool("Show mouse buttons", true));
        final Setting.Bool space = add(new Setting.Bool("Show space bar", true));
        final Setting.Bool cps = add(new Setting.Bool("CPS on mouse buttons", true));
        final Setting.Color pressed = add(new Setting.Color("Pressed colour", 1));
        public Keystrokes() { super("keystrokes", "Keystrokes", "WASD", "Shows WASD, mouse and space presses live.", true, 0.005, 0.62); }

        private void key(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h, String label, boolean down) {
            g.fill(x, y, x + w, y + h, down ? (pressed.argb() & 0x00FFFFFF) | 0xCC000000 : 0x8C000000);
            int c = down ? 0xFF0B1208 : color.argb();
            g.text(f, label, x + (w - f.width(label)) / 2, y + (h - 8) / 2, c, !down);
        }

        @Override protected int[] draw(GuiGraphicsExtractor g, Font f, boolean preview) {
            var o = mc().options;
            int k = 22, gap = 2, row = 0;
            key(g, f, k + gap, 0, k, k, label(o.keyUp, "W"), o.keyUp.isDown());
            row += k + gap;
            key(g, f, 0, row, k, k, label(o.keyLeft, "A"), o.keyLeft.isDown());
            key(g, f, k + gap, row, k, k, label(o.keyDown, "S"), o.keyDown.isDown());
            key(g, f, 2 * (k + gap), row, k, k, label(o.keyRight, "D"), o.keyRight.isDown());
            row += k + gap;
            int width = 3 * k + 2 * gap;
            if (mouse.on()) {
                int hw = (width - gap) / 2;
                key(g, f, 0, row, hw, k, cps.on() ? Clicks.left() + " CPS" : "LMB", o.keyAttack.isDown());
                key(g, f, hw + gap, row, hw, k, cps.on() ? Clicks.right() + " CPS" : "RMB", o.keyUse.isDown());
                row += k + gap;
            }
            if (space.on()) {
                key(g, f, 0, row, width, 12, "▬▬▬", o.keyJump.isDown());
                row += 12 + gap;
            }
            return new int[]{width, row - gap};
        }

        private static String label(KeyMapping km, String fallback) {
            String s = km.getTranslatedKeyMessage().getString();
            return s.length() <= 3 ? s.toUpperCase() : fallback;
        }
    }

    public static final class ArmorStatus extends HudModule {
        final Setting.Choice mode = add(new Setting.Choice("Durability", 0, "Percent", "Remaining", "Hidden"));
        final Setting.Bool hand = add(new Setting.Bool("Show held item", true));
        public ArmorStatus() { super("armor", "Armor Status", "⛨", "Shows your armour and its durability.", true, 0.90, 0.70); }
        @Override protected int[] draw(GuiGraphicsExtractor g, Font f, boolean preview) {
            LocalPlayer p = mc().player;
            if (p == null) return preview ? textBox(g, f, "Armor 100%") : null;
            List<ItemStack> items = new ArrayList<>();
            for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack st = p.getItemBySlot(s);
                if (!st.isEmpty()) items.add(st);
            }
            if (hand.on() && !p.getMainHandItem().isEmpty()) items.add(p.getMainHandItem());
            if (items.isEmpty()) return preview ? textBox(g, f, "No armour") : null;
            int y = 0, w = 18;
            for (ItemStack st : items) {
                if (background.on()) g.fill(0, y, 18, y + 18, 0x55000000);
                g.item(st, 1, y + 1);
                if (st.isDamageableItem() && mode.index() != 2) {
                    int max = st.getMaxDamage(), left = max - st.getDamageValue();
                    float frac = left / (float) Math.max(1, max);
                    int c = frac > 0.5f ? 0xFF8BE33A : frac > 0.2f ? 0xFFFFC23A : 0xFFFF5555;
                    String t = mode.index() == 0 ? Math.round(frac * 100) + "%" : String.valueOf(left);
                    g.text(f, t, 21, y + 5, c, true);
                    w = Math.max(w, 21 + f.width(t));
                } else if (st.getCount() > 1) {
                    String t = "x" + st.getCount();
                    g.text(f, t, 21, y + 5, color.argb(), true);
                    w = Math.max(w, 21 + f.width(t));
                }
                y += 19;
            }
            return new int[]{w, y - 1};
        }
    }

    public static final class PotionEffects extends HudModule {
        public PotionEffects() { super("potions", "Potion Effects", "⚗", "Lists active effects with remaining time.", true, 0.88, 0.30); }
        @Override protected int[] draw(GuiGraphicsExtractor g, Font f, boolean preview) {
            LocalPlayer p = mc().player;
            List<String[]> lines = new ArrayList<>();
            List<Integer> colors = new ArrayList<>();
            if (p != null) {
                for (MobEffectInstance e : p.getActiveEffects()) {
                    String name = e.getEffect().value().getDisplayName().getString();
                    if (e.getAmplifier() > 0) name += " " + roman(e.getAmplifier() + 1);
                    String time = e.isInfiniteDuration() ? "∞" : fmt(e.getDuration() / 20);
                    lines.add(new String[]{name, time});
                    colors.add(0xFF000000 | e.getEffect().value().getColor());
                }
            }
            if (lines.isEmpty()) {
                if (!preview) return null;
                lines.add(new String[]{"Speed II", "1:30"}); colors.add(0xFF7CAFC6);
                lines.add(new String[]{"Strength", "0:45"}); colors.add(0xFFFFC700);
            }
            int w = 0;
            for (String[] l : lines) w = Math.max(w, f.width(l[0]) + f.width(l[1]) + 18);
            int y = 0;
            for (int i = 0; i < lines.size(); i++) {
                if (background.on()) g.fill(0, y, w, y + 13, 0x8C000000);
                g.fill(0, y, 2, y + 13, colors.get(i));
                g.text(f, lines.get(i)[0], 5, y + 3, color.argb(), true);
                g.text(f, lines.get(i)[1], w - 3 - f.width(lines.get(i)[1]), y + 3, 0xFFAAAAAA, true);
                y += 14;
            }
            return new int[]{w, y - 1};
        }
        private static String fmt(int s) { return s / 60 + ":" + String.format("%02d", s % 60); }
        private static String roman(int n) { return switch (n) { case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; case 5 -> "V"; default -> String.valueOf(n); }; }
    }
}
