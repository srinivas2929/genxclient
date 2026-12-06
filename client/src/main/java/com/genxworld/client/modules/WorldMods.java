package com.genxworld.client.modules;

import com.genxworld.client.GenXClient;
import com.genxworld.client.module.Category;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Modules;
import com.genxworld.client.module.Setting;
import com.genxworld.client.ui.WaypointScreen;
import com.genxworld.client.util.Input;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/** Time changer, weather changer and waypoints. */
public final class WorldMods {
    private WorldMods() {}

    static Minecraft mc() { return Minecraft.getInstance(); }

    // ================================================================== Time changer

    public static final class TimeChanger extends Module {
        final Setting.Choice preset = add(new Setting.Choice("Time", 1, "Sunrise", "Day", "Sunset", "Night", "Custom").help("The time of day you want to see. Only you see it; the server's time is unchanged."));
        final Setting.Num custom = add(new Setting.Num("Custom time", 12.0, 0.0, 23.75, 0.25, 2, ":00").<Setting.Num>showIf(() -> preset.index() == 4).help("Pick any hour of the day (0 = midnight, 12 = noon)."));
        final Setting.Bool moving = add(new Setting.Bool("Let time pass", false).help("Starts from the chosen time and then lets the clock run normally."));

        /** Set while code needs the real time (Day Counter). */
        public static volatile boolean bypass;
        private static long startReal = -1, startTicks;

        public TimeChanger() {
            super("time_changer", "Time Changer", Category.WORLD, "TIME", "Always see the time of day you like, for example always day or always night. Only changes what you see.", false);
        }

        @Override public void onEnable() { startReal = -1; }

        /** Ticks to show instead of the real clock, or -1 to keep the real one. */
        public static long override(long real) {
            if (bypass) return -1;
            TimeChanger t = Modules.get(TimeChanger.class);
            if (t == null || !t.isEnabled()) return -1;
            long tod = switch (t.preset.index()) {
                case 0 -> 23000; case 1 -> 6000; case 2 -> 12500; case 3 -> 18000;
                default -> Math.floorMod((long) Math.round(t.custom.v() * 1000) - 6000, 24000L);
            };
            long base = (real / 24000L) * 24000L + tod;
            if (t.moving.on()) {
                if (startReal < 0) { startReal = real; startTicks = base; }
                return startTicks + (real - startReal);
            }
            startReal = -1;
            return base;
        }
    }

    // ================================================================== Weather changer

    public static final class WeatherChanger extends Module {
        final Setting.Choice weather = add(new Setting.Choice("Weather", 0, "Clear", "Rain", "Thunder").help("The weather you want to see. Only you see it."));

        public WeatherChanger() {
            super("weather_changer", "Weather Changer", Category.WORLD, "SKY", "Choose the weather you see: always clear, rain or a thunderstorm. Only changes what you see.", false);
        }

        /** Rain strength to show, or -1 for the real value. */
        public static float rain() {
            WeatherChanger w = Modules.get(WeatherChanger.class);
            if (w == null || !w.isEnabled()) return -1;
            return w.weather.index() == 0 ? 0f : 1f;
        }

        public static float thunder() {
            WeatherChanger w = Modules.get(WeatherChanger.class);
            if (w == null || !w.isEnabled()) return -1;
            return w.weather.index() == 2 ? 1f : 0f;
        }
    }

    // ================================================================== Waypoints

    public static final class Waypoint {
        public String name;
        public int x, y, z;
        public String dim = "overworld";
        public int color = 0xFF7BD64F;
        public boolean visible = true;
        public boolean locked;
        public boolean death;
        public long created = System.currentTimeMillis();

        public Waypoint() {}
        public Waypoint(String name, int x, int y, int z, String dim, int color) {
            this.name = name; this.x = x; this.y = y; this.z = z; this.dim = dim; this.color = color;
        }
    }

    public static final class Waypoints extends Module {
        final Setting.Key addKey = add(new Setting.Key("Add waypoint key", InputConstants.KEY_B).help("Press to save a waypoint where you are standing."));
        final Setting.Key menuKey = add(new Setting.Key("Waypoint list key", InputConstants.KEY_N).help("Opens the list where you can rename, recolour, hide or delete waypoints."));
        final Setting.Key hideKey = add(new Setting.Key("Hide all key", 0).help("Quickly hides or shows all waypoints."));
        final Setting.Bool labels = add(new Setting.Bool("Labels on screen", true).help("Shows each waypoint's name and distance where it is in the world."));
        final Setting.Bool distance = add(new Setting.Bool("Show distance", true).help("Adds how many blocks away each waypoint is."));
        final Setting.Bool beams = add(new Setting.Bool("Light beams", true).help("Draws a tall coloured beam at each waypoint so you can see it from far away."));
        final Setting.Bool edgeArrows = add(new Setting.Bool("Arrows at screen edge", true).help("When a waypoint is behind you or off screen, a small marker at the edge shows which way to turn."));
        final Setting.Bool labelBackground = add(new Setting.Bool("Label background", true).help("Puts a dark box behind each label so it is easy to read."));
        final Setting.Num labelSize = add(new Setting.Num("Label size", 1.0, 0.5, 2.0, 0.05, 2, "x").help("How big the labels are."));
        final Setting.Num maxDistance = add(new Setting.Num("Max distance", 0, 0, 10000, 100, " blocks").help("Hide waypoints further than this. 0 = no limit."));
        final Setting.Num hideNear = add(new Setting.Num("Hide when closer than", 3, 0, 32, 1, " blocks").help("Hides a waypoint's label when you are standing right at it."));
        final Setting.Bool otherDim = add(new Setting.Bool("Show across Nether", true).help("Shows Overworld waypoints in the Nether (at the matching spot) and the other way round."));
        final Setting.Bool deathPoints = add(new Setting.Bool("Death waypoints", true).help("Automatically saves a waypoint where you die, so you can get your items back."));
        final Setting.Num deathLimit = add(new Setting.Num("Death waypoints kept", 3, 1, 20, 1, "").<Setting.Num>showIf(deathPoints::on).help("Older death waypoints are removed after this many."));
        final Setting.Bool removeOnArrival = add(new Setting.Bool("Remove death waypoint on arrival", true).<Setting.Bool>showIf(deathPoints::on).help("A death waypoint disappears once you reach it."));

        private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
        private final Map<String, List<Waypoint>> store = new HashMap<>();
        private boolean loaded, hidden, wasDead;
        private final Random random = new Random();

        public Waypoints() {
            super("waypoints", "Waypoints", Category.WORLD, "WP", "Save places in your world and see them on screen with their distance. Waypoints are saved for each server and world.", true);
            add(new Setting.Action("Waypoint list", "Open list", () -> mc().gui.setScreen(new WaypointScreen(mc().gui.screen(), this)))
                .help("See, rename, recolour, hide or delete your waypoints."));
        }

        // ---------------------------------------------------------- storage

        private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("genxclient-waypoints.json"); }

        private void load() {
            if (loaded) return;
            loaded = true;
            try {
                if (Files.exists(file())) {
                    Map<String, List<Waypoint>> m = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), new TypeToken<Map<String, List<Waypoint>>>() {}.getType());
                    if (m != null) store.putAll(m);
                }
            } catch (Exception e) { GenXClient.LOG.warn("Could not read waypoints", e); }
        }

        public void save() {
            try {
                Path tmp = file().resolveSibling("genxclient-waypoints.json.tmp");
                Files.writeString(tmp, GSON.toJson(store), StandardCharsets.UTF_8);
                Files.move(tmp, file(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception e) { GenXClient.LOG.warn("Could not save waypoints", e); }
        }

        /** Waypoints are kept per server address (or per singleplayer world). */
        public static String worldKey() {
            Minecraft mc = mc();
            ServerData sd = mc.getCurrentServer();
            if (sd != null) return "server:" + sd.ip.toLowerCase(Locale.ROOT);
            if (mc.getSingleplayerServer() != null) return "world:" + mc.getSingleplayerServer().getWorldData().getLevelName();
            return "unknown";
        }

        public List<Waypoint> list() {
            load();
            return store.computeIfAbsent(worldKey(), k -> new ArrayList<>());
        }

        public static String dim() {
            LocalPlayer p = mc().player;
            return p == null ? "overworld" : p.level().dimension().identifier().getPath();
        }

        public Waypoint addHere(String name) {
            LocalPlayer p = mc().player;
            if (p == null) return null;
            List<Waypoint> l = list();
            if (name == null) name = "Waypoint " + (l.size() + 1);
            float hue = random.nextFloat();
            int c = 0xFF000000 | (java.awt.Color.HSBtoRGB(hue, 0.65f, 1f) & 0xFFFFFF);
            Waypoint w = new Waypoint(name, p.getBlockX(), p.getBlockY(), p.getBlockZ(), dim(), c);
            l.add(w);
            save();
            return w;
        }

        public void remove(Waypoint w) { list().remove(w); save(); }

        public boolean hiddenAll() { return hidden; }
        public void setHiddenAll(boolean h) { hidden = h; }

        // ---------------------------------------------------------- ticking

        @Override public void onTick(Minecraft mc) {
            LocalPlayer p = mc.player;
            if (p == null) { wasDead = false; return; }
            if (Input.pressed(addKey.code())) {
                Waypoint w = addHere(null);
                if (w != null) chat("Saved waypoint \"" + w.name + "\" at " + w.x + ", " + w.y + ", " + w.z + ". Press " + Input.name(menuKey.code()) + " to edit.");
            }
            if (Input.pressed(menuKey.code()) && mc.gui.screen() == null) mc.gui.setScreen(new WaypointScreen(null, this));
            if (Input.pressed(hideKey.code())) { hidden = !hidden; chat(hidden ? "Waypoints hidden." : "Waypoints shown."); }

            boolean dead = p.isDeadOrDying();
            if (dead && !wasDead && deathPoints.on()) {
                List<Waypoint> l = list();
                Waypoint w = new Waypoint("Death", p.getBlockX(), p.getBlockY(), p.getBlockZ(), dim(), 0xFFF06560);
                w.death = true;
                l.add(w);
                int deaths = 0;
                for (int i = l.size() - 1; i >= 0; i--) {
                    if (!l.get(i).death) continue;
                    if (++deaths > deathLimit.i() && !l.get(i).locked) l.remove(i);
                }
                save();
            }
            wasDead = dead;
            if (removeOnArrival.on() && !dead && p.tickCount % 10 == 0) {
                boolean changed = list().removeIf(w -> w.death && !w.locked && w.dim.equals(dim())
                    && p.distanceToSqr(w.x + 0.5, w.y, w.z + 0.5) < 9 && System.currentTimeMillis() - w.created > 5000);
                if (changed) save();
            }
        }

        static void chat(String s) {
            Minecraft mc = mc();
            mc.gui.hud.getChat().addClientSystemMessage(Component.literal("[Waypoints] ").withStyle(ChatFormatting.GREEN).append(Component.literal(s).withStyle(ChatFormatting.GRAY)));
        }

        /** Where to show waypoint {@code w} in the current dimension, or null if it should not be shown. */
        Vec3 shownPos(Waypoint w) {
            String d = dim();
            if (w.dim.equals(d)) return new Vec3(w.x + 0.5, w.y + 0.5, w.z + 0.5);
            if (!otherDim.on()) return null;
            if (w.dim.equals("overworld") && d.equals("the_nether")) return new Vec3(w.x / 8.0 + 0.5, w.y + 0.5, w.z / 8.0 + 0.5);
            if (w.dim.equals("the_nether") && d.equals("overworld")) return new Vec3(w.x * 8.0 + 0.5, w.y + 0.5, w.z * 8.0 + 0.5);
            return null;
        }

        // ---------------------------------------------------------- world beams

        void emitBeams(Minecraft mc, float pt) {
            if (!beams.on() || hidden || mc.player == null) return;
            for (Waypoint w : list()) {
                if (!w.visible) continue;
                Vec3 p = shownPos(w);
                if (p == null) continue;
                double dist = Math.sqrt(mc.player.distanceToSqr(p));
                if (maxDistance.i() > 0 && dist > maxDistance.v()) continue;
                int c = (w.color & 0xFFFFFF) | 0x66000000;
                double r = Math.max(0.15, Math.min(2.0, dist / 160.0));
                Gizmos.cuboid(new AABB(p.x - r, mc.level.getMinY(), p.z - r, p.x + r, mc.level.getMaxY(), p.z + r), GizmoStyle.fill(c));
            }
        }

        // ---------------------------------------------------------- labels (HUD)

        /** Draws the floating labels; called from the HUD hook (not movable). */
        public void renderLabels(GuiGraphicsExtractor g) {
            Minecraft mc = mc();
            if (!labels.on() || hidden || mc.player == null || mc.gameRenderer == null) return;
            var cam = mc.gameRenderer.mainCamera();
            Matrix4f m = cam.getViewRotationProjectionMatrix(new Matrix4f());
            Vec3 camPos = cam.position();
            int gw = g.guiWidth(), gh = g.guiHeight();
            var font = mc.font;
            float k = labelSize.f();
            for (Waypoint w : list()) {
                if (!w.visible) continue;
                Vec3 p = shownPos(w);
                if (p == null) continue;
                double dist = Math.sqrt(mc.player.distanceToSqr(p));
                if (maxDistance.i() > 0 && dist > maxDistance.v()) continue;
                if (dist < hideNear.v()) continue;
                Vector4f v = new Vector4f((float) (p.x - camPos.x), (float) (p.y - camPos.y), (float) (p.z - camPos.z), 1f);
                m.transform(v);
                boolean behind = v.w <= 0.05f;
                float nx = v.x / Math.abs(v.w), ny = v.y / Math.abs(v.w);
                float sx = (nx + 1) / 2f * gw, sy = (1 - ny) / 2f * gh;
                boolean off = behind || sx < 0 || sx > gw || sy < 0 || sy > gh;
                String text = w.name + (distance.on() ? "  " + (int) dist + "m" : "");
                if (off) {
                    if (!edgeArrows.on()) continue;
                    float dx = behind ? -nx : nx, dy = behind ? ny : -ny;
                    float len = (float) Math.sqrt(dx * dx + dy * dy);
                    if (len < 1e-4f) { dx = 0; dy = 1; len = 1; }
                    dx /= len; dy /= len;
                    float cx = gw / 2f, cy = gh / 2f, margin = 14;
                    float t = Math.min((gw / 2f - margin) / Math.max(1e-4f, Math.abs(dx)), (gh / 2f - margin) / Math.max(1e-4f, Math.abs(dy)));
                    int ax = Math.round(cx + dx * t), ay = Math.round(cy + dy * t);
                    g.fill(ax - 3, ay - 3, ax + 3, ay + 3, 0xFF000000);
                    g.fill(ax - 2, ay - 2, ax + 2, ay + 2, w.color | 0xFF000000);
                    continue;
                }
                var pose = g.pose();
                pose.pushMatrix();
                pose.translate(sx, sy);
                pose.scale(k, k);
                int tw = font.width(text);
                // diamond marker
                int c = w.color | 0xFF000000;
                for (int i = 0; i < 4; i++) g.fill(-i, -10 + i, i + 1, -9 + i, c);
                for (int i = 0; i < 4; i++) g.fill(-3 + i, -6 + i, 4 - i, -5 + i, c);
                if (labelBackground.on()) g.fill(-tw / 2 - 3, 0, tw / 2 + 3, 11, 0x80000000);
                g.text(font, text, -tw / 2, 2, 0xFFFFFFFF, true);
                pose.popMatrix();
            }
        }
    }
}
