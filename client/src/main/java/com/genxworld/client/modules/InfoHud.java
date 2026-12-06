package com.genxworld.client.modules;

import com.genxworld.client.module.Category;
import com.genxworld.client.module.HudModule;
import com.genxworld.client.module.Setting;
import com.genxworld.client.ui.HudDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Small text HUD elements: FPS, ping, memory, coordinates, speed, day counter, server address, totems. */
public final class InfoHud {
    private InfoHud() {}

    static Minecraft mc() { return Minecraft.getInstance(); }

    /** Shared "label" option: show "FPS: 120" or just "120 FPS". */
    abstract static class Labeled extends HudModule {
        final Setting.Choice labelStyle;
        final Setting.Color valueColor;
        Labeled(String id, String name, String icon, String desc, boolean on, double x, double y, String... styles) {
            super(id, name, Category.HUD, icon, desc, on, x, y);
            labelStyle = add(new Setting.Choice("Label", 0, styles).help("How the text is written."));
            valueColor = add(new Setting.Color("Number colour", 0xFFFFFFFF, false).help("Colour of the number itself."));
        }
        int[] show(HudDraw d, String label, String value, String suffix) {
            return switch (labelStyle.index()) {
                case 0 -> d.labelBox(label + ": ", value + suffix, valueColor.argb());
                case 1 -> d.labelBox("", value + suffix, valueColor.argb());
                default -> d.labelBox("", value, valueColor.argb());
            };
        }
    }

    // ------------------------------------------------------------------ FPS

    public static final class Fps extends Labeled {
        final Setting.Bool colourByValue = add(new Setting.Bool("Colour by speed", false)
            .help("Green when the game is smooth, yellow when it slows down, red when it lags."));
        public Fps() { super("fps", "FPS", "FPS", "Shows how many frames per second your game is drawing.", true, 0.0, 0.0,
            "FPS: 120", "120 FPS", "120"); }
        @Override protected int[] draw(GuiGraphicsExtractor g, HudDraw d, boolean preview) {
            int fps = mc().getFps();
            if (colourByValue.on()) {
                int c = fps >= 60 ? 0xFF7BD64F : fps >= 30 ? 0xFFF3B74A : 0xFFF06560;
                return labelStyle.index() == 0 ? d.labelBox("FPS: ", String.valueOf(fps), c) : d.labelBox("", fps + (labelStyle.index() == 1 ? " FPS" : ""), c);
            }
            return show(d, "FPS", String.valueOf(fps), labelStyle.index() == 0 ? "" : " FPS");
        }
    }

    // ------------------------------------------------------------------ Ping

    public static final class Ping extends Labeled {
        final Setting.Bool colourByValue = add(new Setting.Bool("Colour by ping", true)
            .help("Green for a good connection, yellow for okay, red for slow."));
        final Setting.Bool hideInSingleplayer = add(new Setting.Bool("Hide in singleplayer", true)
            .help("Singleplayer has no real ping, so the number is hidden there."));
        public Ping() { super("ping", "Ping", "ms", "Shows your connection delay to the server in milliseconds.", false, 0.0, 0.07,
            "Ping: 42 ms", "42 ms", "42"); }
        @Override protected int[] draw(GuiGraphicsExtractor g, HudDraw d, boolean preview) {
            Minecraft mc = mc();
            int ms = -1;
            if (mc.player != null && mc.getConnection() != null) {
                PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
                if (info != null) ms = info.getLatency();
            }
            if (ms < 0 || (hideInSingleplayer.on() && mc.isLocalServer() && !preview)) { if (!preview) return null; ms = 42; }
            if (colourByValue.on()) {
                int c = ms < 80 ? 0xFF7BD64F : ms < 160 ? 0xFFF3B74A : 0xFFF06560;
                return labelStyle.index() == 0 ? d.labelBox("Ping: ", ms + " ms", c) : d.labelBox("", ms + (labelStyle.index() == 1 ? " ms" : ""), c);
            }
            return show(d, "Ping", String.valueOf(ms), " ms");
        }
    }

    // ------------------------------------------------------------------ Memory

    public static final class Memory extends HudModule {
        final Setting.Choice style = add(new Setting.Choice("Show as", 0, "Percent", "Used / Max", "Both").help("How memory use is written."));
        final Setting.Bool bar = add(new Setting.Bool("Show bar", false).help("Adds a small bar that fills up as memory is used."));
        public Memory() { super("memory", "Memory Usage", Category.HUD, "RAM", "Shows how much memory (RAM) Minecraft is using right now.", false, 0.0, 0.14); }
        @Override protected int[] draw(GuiGraphicsExtractor g, HudDraw d, boolean preview) {
            Runtime rt = Runtime.getRuntime();
            long max = rt.maxMemory(), used = rt.totalMemory() - rt.freeMemory();
            int pct = (int) (used * 100 / Math.max(1, max));
            String mb = (used >> 20) + " / " + (max >> 20) + " MB";
            String s = switch (style.index()) { case 0 -> "Memory: " + pct + "%"; case 1 -> "Memory: " + mb; default -> "Memory: " + pct + "% (" + mb + ")"; };
            int[] size = d.textBox(s);
            if (!bar.on()) return size;
            int y = size[1];
            int w = size[0];
            d.box(0, y, w, 4);
            int c = pct < 70 ? 0xFF7BD64F : pct < 90 ? 0xFFF3B74A : 0xFFF06560;
            g.fill(1, y + 1, 1 + (w - 2) * pct / 100, y + 3, c);
            return new int[]{w, y + 4};
        }
    }

    // ------------------------------------------------------------------ Coordinates

    public static final class Coordinates extends HudModule {
        final Setting.Choice layout = add(new Setting.Choice("Layout", 0, "Lines", "One line").help("Each value on its own line, or everything on one line."));
        final Setting.Bool onlyY = add(new Setting.Bool("Only Y level", false).help("Shows just your height (handy for mining)."));
        final Setting.Bool direction = add(new Setting.Bool("Direction", true).help("Shows which way you are facing, like North or South-East."));
        final Setting.Bool axis = add(new Setting.Bool("Direction axis", true).<Setting.Bool>showIf(direction::on).help("Adds which numbers go up when you walk forward, like +X or -Z."));
        final Setting.Bool biome = add(new Setting.Bool("Biome", true).help("Shows the name of the biome you are standing in."));
        final Setting.Bool nether = add(new Setting.Bool("Other dimension", false).help("Shows the matching Nether position in the Overworld, and the Overworld position in the Nether."));
        final Setting.Bool chunk = add(new Setting.Bool("Chunk", false).help("Shows which chunk you are in and where inside it."));
        final Setting.Bool decimals = add(new Setting.Bool("Exact position", false).help("Shows positions with one decimal place."));
        final Setting.Color labelColor = add(new Setting.Color("Label colour", 0xFFAAAAAA, false).help("Colour of X, Y, Z and the other labels."));
        public Coordinates() { super("coordinates", "Coordinates", Category.HUD, "XYZ",
            "Shows where you are: X, Y and Z, plus direction, biome and more if you want.", true, 0.0, 0.22); }

        @Override protected int[] draw(GuiGraphicsExtractor g, HudDraw d, boolean preview) {
            LocalPlayer p = mc().player;
            double x = p == null ? 120.5 : p.getX(), y = p == null ? 64 : p.getY(), z = p == null ? -340.5 : p.getZ();
            float yaw = p == null ? 200 : p.getYRot();
            List<String[]> rows = new ArrayList<>();
            String fx = num(x), fy = num(y), fz = num(z);
            if (onlyY.on()) rows.add(new String[]{"Y ", fy});
            else { rows.add(new String[]{"X ", fx}); rows.add(new String[]{"Y ", fy}); rows.add(new String[]{"Z ", fz}); }
            if (direction.on()) rows.add(new String[]{"Facing ", facing(yaw) + (axis.on() ? " (" + axisOf(yaw) + ")" : "")});
            if (biome.on()) rows.add(new String[]{"Biome ", biomeName(p, preview)});
            if (nether.on() && p != null) {
                String dim = p.level().dimension().identifier().getPath();
                if (dim.equals("the_nether")) rows.add(new String[]{"Overworld ", (int) Math.floor(x * 8) + ", " + (int) Math.floor(z * 8)});
                else if (dim.equals("overworld")) rows.add(new String[]{"Nether ", (int) Math.floor(x / 8) + ", " + (int) Math.floor(z / 8)});
            } else if (nether.on()) rows.add(new String[]{"Nether ", "15, -42"});
            if (chunk.on()) {
                int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
                rows.add(new String[]{"Chunk ", (bx >> 4) + ", " + (bz >> 4) + "  in " + (bx & 15) + ", " + (bz & 15)});
            }
            int lc = labelColor.argb(), vc = d.color();
            if (layout.index() == 1) {
                StringBuilder sb = new StringBuilder();
                int w = 0;
                for (String[] r : rows) w += d.width(r[0]) + d.width(r[1]) + 8;
                w = w - 8 + 2 * HudDraw.PAD_X;
                int h = 15;
                d.box(0, 0, w, h);
                int cx = HudDraw.PAD_X;
                for (String[] r : rows) {
                    d.text(r[0], cx, 4, lc); cx += d.width(r[0]);
                    d.text(r[1], cx, 4, vc); cx += d.width(r[1]) + 8;
                }
                return new int[]{w, h};
            }
            int w = 0;
            for (String[] r : rows) w = Math.max(w, d.width(r[0]) + d.width(r[1]));
            w += 2 * HudDraw.PAD_X;
            int h = rows.size() * 10 + 2 * HudDraw.PAD_Y - 1;
            d.box(0, 0, w, h);
            int ry = HudDraw.PAD_Y + 1;
            for (String[] r : rows) {
                d.text(r[0], HudDraw.PAD_X, ry, lc);
                d.text(r[1], HudDraw.PAD_X + d.width(r[0]), ry, vc);
                ry += 10;
            }
            return new int[]{w, h};
        }

        private String num(double v) { return decimals.on() ? String.format(Locale.ROOT, "%.1f", v) : String.valueOf((int) Math.floor(v)); }

        static String facing(float yaw) {
            float a = ((yaw % 360) + 360) % 360;
            String[] n = {"South", "South-West", "West", "North-West", "North", "North-East", "East", "South-East"};
            return n[Math.round(a / 45f) % 8];
        }

        static String axisOf(float yaw) {
            float a = ((yaw % 360) + 360) % 360;
            int q = Math.round(a / 90f) % 4;
            return switch (q) { case 0 -> "+Z"; case 1 -> "-X"; case 2 -> "-Z"; default -> "+X"; };
        }

        static String biomeName(LocalPlayer p, boolean preview) {
            if (p == null) return "Plains";
            try {
                BlockPos pos = p.blockPosition();
                return p.level().getBiome(pos).unwrapKey().map(k -> pretty(k.identifier().getPath())).orElse("Unknown");
            } catch (Throwable t) { return "Unknown"; }
        }

        static String pretty(String id) {
            StringBuilder sb = new StringBuilder();
            for (String part : id.split("_")) {
                if (part.isEmpty()) continue;
                if (sb.length() > 0) sb.append(' ');
                sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
            }
            return sb.toString();
        }
    }

    // ------------------------------------------------------------------ Speed

    public static final class Speed extends HudModule {
        final Setting.Choice unit = add(new Setting.Choice("Unit", 0, "Blocks/s", "km/h").help("Blocks per second, or kilometres per hour (1 block = 1 metre)."));
        final Setting.Bool vertical = add(new Setting.Bool("Count up and down", false).help("Also counts falling and jumping, not just walking speed."));
        final Setting.Num smoothing = add(new Setting.Num("Smoothing", 5, 1, 20, 1, " ticks").help("Higher numbers make the value jump around less."));
        private final double[] samples = new double[20];
        private int idx;
        private double lastX, lastY, lastZ;
        private boolean has;
        public Speed() { super("speed", "Speed Meter", Category.HUD, "SPD", "Shows how fast you are moving.", false, 0.0, 0.40); }
        @Override public void onTick(Minecraft mc) {
            LocalPlayer p = mc.player;
            if (p == null) { has = false; return; }
            if (has) {
                double dx = p.getX() - lastX, dy = vertical.on() ? p.getY() - lastY : 0, dz = p.getZ() - lastZ;
                samples[idx++ % samples.length] = Math.sqrt(dx * dx + dy * dy + dz * dz) * 20;
            }
            lastX = p.getX(); lastY = p.getY(); lastZ = p.getZ(); has = true;
        }
        @Override protected int[] draw(GuiGraphicsExtractor g, HudDraw d, boolean preview) {
            int n = Math.min(smoothing.i(), samples.length);
            double sum = 0;
            for (int i = 0; i < n; i++) sum += samples[Math.floorMod(idx - 1 - i, samples.length)];
            double bps = preview && mc().player == null ? 5.61 : sum / n;
            String v = unit.index() == 0 ? String.format(Locale.ROOT, "%.2f blocks/s", bps) : String.format(Locale.ROOT, "%.1f km/h", bps * 3.6);
            return d.textBox("Speed: " + v);
        }
    }

    // ------------------------------------------------------------------ Day counter

    public static final class DayCounter extends HudModule {
        final Setting.Bool clock = add(new Setting.Bool("Show time of day", true).help("Adds the in-game time like 14:30."));
        public DayCounter() { super("day_counter", "Day Counter", Category.HUD, "DAY", "Shows which Minecraft day it is in this world.", false, 0.0, 0.48); }
        @Override protected int[] draw(GuiGraphicsExtractor g, HudDraw d, boolean preview) {
            var level = mc().level;
            long t;
            if (level == null) t = 24000L * 41 + 8000;
            else { WorldMods.TimeChanger.bypass = true; try { t = level.getOverworldClockTime(); } finally { WorldMods.TimeChanger.bypass = false; } }
            long day = t / 24000L + 1;
            String s = "Day " + day;
            if (clock.on()) {
                long tod = (t % 24000L + 6000) % 24000L;   // tick 0 = 06:00
                s += String.format(Locale.ROOT, "  %02d:%02d", tod / 1000, (tod % 1000) * 60 / 1000);
            }
            return d.textBox(s);
        }
    }

    // ------------------------------------------------------------------ Server address

    public static final class ServerAddress extends HudModule {
        final Setting.Bool showName = add(new Setting.Bool("Show server name", false).help("Shows the name from your server list instead of the address."));
        final Setting.Bool icon = add(new Setting.Bool("Show port", false).help("Adds the port number if the address has one."));
        public ServerAddress() { super("server_address", "Server Address", Category.HUD, "IP", "Shows the address of the server you are playing on.", false, 0.0, 0.30); }
        @Override protected int[] draw(GuiGraphicsExtractor g, HudDraw d, boolean preview) {
            Minecraft mc = mc();
            ServerData sd = mc.getCurrentServer();
            String s;
            if (sd != null) {
                String ip = sd.ip;
                if (!icon.on()) ip = ip.replaceAll(":\\d+$", "");
                s = showName.on() ? sd.name : ip;
            } else if (mc.isLocalServer()) s = "Singleplayer";
            else if (preview) s = "mc.genxworld.in";
            else return null;
            return d.textBox(s);
        }
    }

    // ------------------------------------------------------------------ Totems

    public static final class TotemCounter extends HudModule {
        final Setting.Bool hideWhenNone = add(new Setting.Bool("Hide when you have none", false).help("Hides the counter when you carry no totems."));
        final Setting.Bool warn = add(new Setting.Bool("Red when out", true).help("The number turns red when you have no totems left."));
        public TotemCounter() { super("totem_counter", "Totem Counter", Category.PVP, "TOT", "Shows how many Totems of Undying you are carrying.", false, 0.5, 0.80); noTextSettings(); }
        @Override protected int[] draw(GuiGraphicsExtractor g, HudDraw d, boolean preview) {
            LocalPlayer p = mc().player;
            int n = 0;
            if (p != null) {
                for (ItemStack st : p.getInventory().getNonEquipmentItems()) if (st.getItem() == Items.TOTEM_OF_UNDYING) n += st.getCount();
                if (p.getOffhandItem().getItem() == Items.TOTEM_OF_UNDYING) n += p.getOffhandItem().getCount();
            } else n = 3;
            if (n == 0 && hideWhenNone.on() && !preview) return null;
            String s = String.valueOf(n);
            int w = 18 + 2 + d.width(s) + 4, h = 18;
            d.box(0, 0, w, h);
            d.item(new ItemStack(Items.TOTEM_OF_UNDYING), 1, 1);
            g.text(d.font, s, 20, 5, n == 0 && warn.on() ? 0xFFF06560 : 0xFFFFFFFF, true);
            return new int[]{w, h};
        }
    }
}
