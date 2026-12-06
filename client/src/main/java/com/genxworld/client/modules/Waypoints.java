package com.genxworld.client.modules;

import com.genxworld.client.GenXClient;
import com.genxworld.client.module.Category;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Setting;
import com.genxworld.client.ui.WaypointScreen;
import com.genxworld.client.util.Input;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Waypoints: saved places (or single blocks) shown on screen with their distance, sorted into
 * folders, per server and world. Works across dimensions (with Nether conversion) and can guide
 * you to one waypoint with an on-screen compass.
 */
public final class Waypoints extends Module {
    public static final int[] COLOURS = {0xFFD9822B, 0xFFFFE34D, 0xFF7BD64F, 0xFF55FFFF, 0xFF4F8DFF, 0xFFB57CFF, 0xFFFF77CC, 0xFFF06560, 0xFFFFFFFF, 0xFF9A9A9A};

    final Setting.Key addKey = add(new Setting.Key("Add here key", InputConstants.KEY_B).help("Saves a waypoint where you are standing."));
    final Setting.Key blockKey = add(new Setting.Key("Mark block key", InputConstants.KEY_V).help("Saves the block you are looking at as a waypoint (it gets an outline)."));
    final Setting.Key menuKey = add(new Setting.Key("Waypoint list key", InputConstants.KEY_N).help("Opens the waypoint list: folders, edit, move, share and more."));
    final Setting.Key hideKey = add(new Setting.Key("Hide all key", 0).help("Quickly hides or shows all waypoints."));
    final Setting.Bool labels = add(new Setting.Bool("Labels on screen", true).help("Shows each waypoint's name where it is in the world."));
    final Setting.Bool distance = add(new Setting.Bool("Show distance", true).help("Adds how many blocks away each waypoint is."));
    final Setting.Bool coords = add(new Setting.Bool("Show coordinates", false).help("Adds the X Y Z under each label."));
    final Setting.Bool beams = add(new Setting.Bool("Light beams", true).help("Draws a tall coloured beam at each waypoint so you can see it from far away."));
    final Setting.Bool edgeArrows = add(new Setting.Bool("Markers at screen edge", true).help("When a waypoint is behind you or off screen, a small marker at the edge shows which way to turn."));
    final Setting.Bool labelBackground = add(new Setting.Bool("Label background", true).help("Puts a dark box behind each label so it is easy to read."));
    final Setting.Num labelSize = add(new Setting.Num("Label size", 1.0, 0.5, 2.0, 0.05, 2, "x").help("How big the labels are."));
    final Setting.Num maxDistance = add(new Setting.Num("Max distance", 0, 0, 20000, 100, " blocks").help("Hides waypoints further away than this. 0 = no limit."));
    final Setting.Num hideNear = add(new Setting.Num("Hide when closer than", 3, 0, 32, 1, " blocks").help("Hides a waypoint's label when you are standing right next to it."));
    final Setting.Bool otherDim = add(new Setting.Bool("Show across Nether", true).help("Shows Overworld waypoints in the Nether at the matching spot (divided by 8), and the other way round."));
    final Setting.Bool deathPoints = add(new Setting.Bool("Death waypoints", true).help("Saves a waypoint where you die (in the Deaths folder) so you can get your items back."));
    final Setting.Num deathLimit = add(new Setting.Num("Death waypoints kept", 3, 1, 20, 1, "").<Setting.Num>showIf(deathPoints::on).help("Older death waypoints are removed after this many."));
    final Setting.Bool navigator = add(new Setting.Bool("Guide compass", true).help("When you choose Navigate on a waypoint, a small compass at the top of the screen points the way."));

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Everything saved for one server or world. */
    public static final class WorldData {
        public List<Waypoint> points = new ArrayList<>();
        public List<String> folders = new ArrayList<>();
        public Set<String> hiddenFolders = new LinkedHashSet<>();
    }

    private final Map<String, WorldData> store = new HashMap<>();
    private boolean loaded, hidden, wasDead;
    private Waypoint target;
    private final Random random = new Random();

    public Waypoints() {
        super("waypoints", "Waypoints", Category.WORLD, "WP",
            "Save places or single blocks, sort them into folders, and see them on screen with their distance. Saved for each server and world.", true);
        add(new Setting.Action("Waypoint list", "Open list", () -> mc().gui.setScreen(new WaypointScreen(mc().gui.screen(), this)))
            .help("See, edit, move, share or delete your waypoints and folders."));
    }

    // ---------------------------------------------------------- storage

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("genxclient-waypoints.json"); }

    private void load() {
        if (loaded) return;
        loaded = true;
        try {
            if (!Files.exists(file())) return;
            JsonObject root = JsonParser.parseString(Files.readString(file(), StandardCharsets.UTF_8)).getAsJsonObject();
            for (var e : root.entrySet()) {
                JsonElement v = e.getValue();
                WorldData d;
                if (v.isJsonArray()) {   // old format: just a list of waypoints
                    d = new WorldData();
                    d.points = GSON.fromJson(v, new TypeToken<List<Waypoint>>() {}.getType());
                } else d = GSON.fromJson(v, WorldData.class);
                if (d.points == null) d.points = new ArrayList<>();
                if (d.folders == null) d.folders = new ArrayList<>();
                if (d.hiddenFolders == null) d.hiddenFolders = new LinkedHashSet<>();
                store.put(e.getKey(), d);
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

    public WorldData data() {
        load();
        return store.computeIfAbsent(worldKey(), k -> new WorldData());
    }

    public List<Waypoint> list() { return data().points; }

    public static String dim() {
        LocalPlayer p = mc().player;
        return p == null ? "overworld" : p.level().dimension().identifier().getPath();
    }

    public int nextColour() { return COLOURS[random.nextInt(COLOURS.length)]; }

    public Waypoint addHere(String name) {
        LocalPlayer p = mc().player;
        if (p == null) return null;
        return add(name, p.getBlockX(), p.getBlockY(), p.getBlockZ(), false);
    }

    /** Marks the block under the crosshair. Returns null if you are not looking at a block. */
    public Waypoint addLookedBlock(String name) {
        Minecraft mc = mc();
        if (!(mc.hitResult instanceof BlockHitResult bh) || mc.hitResult.getType() != HitResult.Type.BLOCK || mc.level == null) return null;
        BlockPos pos = bh.getBlockPos();
        if (name == null) name = mc.level.getBlockState(pos).getBlock().getName().getString();
        Waypoint w = add(name, pos.getX(), pos.getY(), pos.getZ(), true);
        w.beam = false;
        save();
        return w;
    }

    public Waypoint add(String name, int x, int y, int z, boolean block) {
        List<Waypoint> l = list();
        if (name == null || name.isBlank()) name = "Waypoint " + (l.size() + 1);
        Waypoint w = new Waypoint(name, x, y, z, dim(), nextColour());
        w.block = block;
        l.add(w);
        save();
        return w;
    }

    public void remove(Waypoint w) { list().remove(w); if (target == w) target = null; save(); }

    public boolean hiddenAll() { return hidden; }
    public void setHiddenAll(boolean h) { hidden = h; }
    public Waypoint target() { return target; }
    public void setTarget(Waypoint w) { target = w; }

    public boolean folderHidden(String f) { return !f.isEmpty() && data().hiddenFolders.contains(f); }

    public void addFolder(String name) {
        WorldData d = data();
        if (!name.isBlank() && !d.folders.contains(name)) d.folders.add(name);
        save();
    }

    public void renameFolder(String from, String to) {
        WorldData d = data();
        if (to.isBlank() || d.folders.contains(to)) return;
        int i = d.folders.indexOf(from);
        if (i >= 0) d.folders.set(i, to);
        for (Waypoint w : d.points) if (from.equals(w.folder())) w.folder = to;
        if (d.hiddenFolders.remove(from)) d.hiddenFolders.add(to);
        save();
    }

    /** Deletes the folder; its waypoints move out of it (nothing is lost). */
    public void deleteFolder(String name) {
        WorldData d = data();
        d.folders.remove(name);
        d.hiddenFolders.remove(name);
        for (Waypoint w : d.points) if (name.equals(w.folder())) w.folder = "";
        save();
    }

    public void toggleFolder(String name) {
        WorldData d = data();
        if (!d.hiddenFolders.remove(name)) d.hiddenFolders.add(name);
        save();
    }

    // ---------------------------------------------------------- ticking

    @Override public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) { wasDead = false; return; }
        if (Input.pressed(addKey.code())) {
            Waypoint w = addHere(null);
            if (w != null) chat("Saved \"" + w.name + "\" at " + w.x + ", " + w.y + ", " + w.z + ". Press " + Input.name(menuKey.code()) + " to edit.");
        }
        if (Input.pressed(blockKey.code())) {
            Waypoint w = addLookedBlock(null);
            chat(w == null ? "Look at a block first." : "Marked " + w.name + " at " + w.x + ", " + w.y + ", " + w.z + ".");
        }
        if (Input.pressed(menuKey.code()) && mc.gui.screen() == null) mc.gui.setScreen(new WaypointScreen(null, this));
        if (Input.pressed(hideKey.code())) { hidden = !hidden; chat(hidden ? "Waypoints hidden." : "Waypoints shown."); }

        boolean dead = p.isDeadOrDying();
        if (dead && !wasDead && deathPoints.on()) {
            WorldData d = data();
            if (!d.folders.contains("Deaths")) d.folders.add("Deaths");
            Waypoint w = new Waypoint("Death", p.getBlockX(), p.getBlockY(), p.getBlockZ(), dim(), 0xFFF06560);
            w.death = true;
            w.folder = "Deaths";
            w.temporary = true;
            d.points.add(w);
            int deaths = 0;
            for (int i = d.points.size() - 1; i >= 0; i--) {
                if (!d.points.get(i).death) continue;
                if (++deaths > deathLimit.i() && !d.points.get(i).locked) d.points.remove(i);
            }
            save();
        }
        wasDead = dead;
        if (!dead && p.tickCount % 10 == 0) {
            boolean changed = list().removeIf(w -> w.temporary && !w.locked && w.dim.equals(dim())
                && p.distanceToSqr(w.x + 0.5, w.y, w.z + 0.5) < 9 && System.currentTimeMillis() - w.created > 5000);
            if (target != null && !list().contains(target)) target = null;
            if (changed) save();
        }
    }

    static void chat(String s) {
        mc().gui.hud.getChat().addClientSystemMessage(Component.literal("[Waypoints] ").withStyle(ChatFormatting.GOLD).append(Component.literal(s).withStyle(ChatFormatting.GRAY)));
    }

    /** Is the waypoint drawn right now (visibility, folder, hide-all)? */
    boolean shown(Waypoint w) { return !hidden && w.visible && !folderHidden(w.folder()); }

    /** Where to show waypoint {@code w} in the current dimension, or null. */
    public Vec3 shownPos(Waypoint w) {
        String d = dim();
        if (w.dim.equals(d) || w.allDims) return new Vec3(w.x + 0.5, w.y + 0.5, w.z + 0.5);
        if (!otherDim.on()) return null;
        if (w.dim.equals("overworld") && d.equals("the_nether")) return new Vec3(w.x / 8.0 + 0.5, w.y + 0.5, w.z / 8.0 + 0.5);
        if (w.dim.equals("the_nether") && d.equals("overworld")) return new Vec3(w.x * 8.0 + 0.5, w.y + 0.5, w.z * 8.0 + 0.5);
        return null;
    }

    // ---------------------------------------------------------- world drawing (beams, block outlines)

    void emitBeams(Minecraft mc, float pt) {
        if (hidden || mc.player == null || mc.level == null) return;
        for (Waypoint w : list()) {
            if (!shown(w)) continue;
            Vec3 p = shownPos(w);
            if (p == null) continue;
            double dist = Math.sqrt(mc.player.distanceToSqr(p));
            if (maxDistance.i() > 0 && dist > maxDistance.v()) continue;
            if (w.block && w.dim.equals(dim())) {
                int c = (w.color & 0xFFFFFF);
                Gizmos.cuboid(new AABB(w.x, w.y, w.z, w.x + 1, w.y + 1, w.z + 1).inflate(0.004), GizmoStyle.strokeAndFill(0xFF000000 | c, 2.5f, 0x30000000 | c)).setAlwaysOnTop();
            }
            if (beams.on() && w.beam) {
                int c = (w.color & 0xFFFFFF) | 0x66000000;
                double r = Math.max(0.15, Math.min(2.0, dist / 160.0));
                Gizmos.cuboid(new AABB(p.x - r, mc.level.getMinY(), p.z - r, p.x + r, mc.level.getMaxY(), p.z + r), GizmoStyle.fill(c));
            }
        }
    }

    // ---------------------------------------------------------- labels and guide compass (HUD)

    public void renderLabels(GuiGraphicsExtractor g) {
        Minecraft mc = mc();
        if (mc.player == null || mc.gameRenderer == null) return;
        if (navigator.on() && target != null) drawCompass(g, mc, target);
        if (!labels.on() || hidden) return;
        var cam = mc.gameRenderer.mainCamera();
        Matrix4f m = cam.getViewRotationProjectionMatrix(new Matrix4f());
        Vec3 camPos = cam.position();
        int gw = g.guiWidth(), gh = g.guiHeight();
        var font = mc.font;
        float k = labelSize.f();
        Vector4f v = new Vector4f();
        for (Waypoint w : list()) {
            if (!shown(w)) continue;
            Vec3 p = shownPos(w);
            if (p == null) continue;
            double dist = Math.sqrt(mc.player.distanceToSqr(p));
            if (maxDistance.i() > 0 && dist > maxDistance.v()) continue;
            if (dist < hideNear.v() && w != target) continue;
            v.set((float) (p.x - camPos.x), (float) (p.y - camPos.y), (float) (p.z - camPos.z), 1f);
            m.transform(v);
            boolean behind = v.w <= 0.05f;
            float nx = v.x / Math.abs(v.w), ny = v.y / Math.abs(v.w);
            float sx = (nx + 1) / 2f * gw, sy = (1 - ny) / 2f * gh;
            boolean off = behind || sx < 0 || sx > gw || sy < 0 || sy > gh;
            int c = w.color | 0xFF000000;
            if (off) {
                if (!edgeArrows.on()) continue;
                float dx = behind ? -nx : nx, dy = behind ? ny : -ny;
                float len = (float) Math.sqrt(dx * dx + dy * dy);
                if (len < 1e-4f) { dx = 0; dy = 1; len = 1; }
                dx /= len; dy /= len;
                float cx = gw / 2f, cy = gh / 2f, margin = 12;
                float t = Math.min((gw / 2f - margin) / Math.max(1e-4f, Math.abs(dx)), (gh / 2f - margin) / Math.max(1e-4f, Math.abs(dy)));
                int ax = Math.round(cx + dx * t), ay = Math.round(cy + dy * t);
                g.fill(ax - 3, ay - 3, ax + 3, ay + 3, 0xFF000000);
                g.fill(ax - 2, ay - 2, ax + 2, ay + 2, c);
                continue;
            }
            String text = w.name + (distance.on() ? "  " + fmtDist(dist) : "");
            String sub = coords.on() ? w.x + " " + w.y + " " + w.z : null;
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(sx, sy);
            pose.scale(k, k);
            int tw = font.width(text), sw = sub == null ? 0 : font.width(sub);
            int bw = Math.max(tw, sw);
            for (int i = 0; i < 4; i++) g.fill(-i, -10 + i, i + 1, -9 + i, c);
            for (int i = 0; i < 4; i++) g.fill(-3 + i, -6 + i, 4 - i, -5 + i, c);
            int h = sub == null ? 11 : 21;
            if (labelBackground.on()) g.fill(-bw / 2 - 3, 0, bw / 2 + 3, h, 0x80000000);
            g.text(font, text, -tw / 2, 2, w == target ? 0xFFFFE34D : 0xFFFFFFFF, true);
            if (sub != null) g.text(font, sub, -sw / 2, 12, 0xFFAAAAAA, true);
            pose.popMatrix();
        }
    }

    public static String fmtDist(double d) { return d >= 10000 ? String.format(Locale.ROOT, "%.1fk", d / 1000) : (int) d + "m"; }

    private void drawCompass(GuiGraphicsExtractor g, Minecraft mc, Waypoint w) {
        Vec3 p = shownPos(w);
        int gw = g.guiWidth();
        var font = mc.font;
        String text;
        if (p == null) text = w.name + "  (in " + Waypoint.dimLabel(w.dim) + ")";
        else {
            double dx = p.x - mc.player.getX(), dz = p.z - mc.player.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz + Math.pow(p.y - mc.player.getY(), 2));
            float angle = (float) Math.toDegrees(Math.atan2(-dx, dz)) - mc.player.getYRot();
            angle = ((angle % 360) + 540) % 360 - 180;   // -180..180, 0 = straight ahead
            String[] arrows = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
            String arrow = arrows[Math.floorMod(Math.round(angle / 45f), 8)];
            int dy = (int) Math.round(p.y - mc.player.getY());
            text = arrow + "  " + w.name + "  " + fmtDist(dist) + (Math.abs(dy) > 3 ? (dy > 0 ? "  ↑" + dy : "  ↓" + (-dy)) : "");
        }
        int tw = font.width(text);
        int x = gw / 2 - tw / 2, y = 4;
        g.fill(x - 5, y - 2, x + tw + 5, y + 11, 0x90000000);
        g.fill(x - 5, y + 11, x + tw + 5, y + 12, w.color | 0xFF000000);
        g.text(font, text, x, y + 1, 0xFFFFFFFF, true);
    }
}
