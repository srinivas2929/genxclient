package com.genxworld.perf;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Settings in config/genxperformance.json. Public static fields are read on hot
 * paths (plain field reads, no allocation). The GenX Client mod menu edits them too.
 */
public final class PerfConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Master switch. */
    public static volatile boolean enabled = true;
    /** Don't draw mobs/armour stands/etc. beyond this many blocks (0 = off). Players are always drawn. */
    public static volatile int entityDistance = 64;
    /** Separate, shorter distance for dropped items and XP orbs (0 = off). */
    public static volatile int itemDistance = 40;
    /** Max new particles per client tick; extra ones are skipped (0 = no limit). */
    public static volatile int particlesPerTick = 250;
    /** FPS cap while the game window is not focused (0 = off). */
    public static volatile int backgroundFps = 30;
    /** FPS cap while minimized. */
    public static volatile int minimizedFps = 5;

    private PerfConfig() {}

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("genxperformance.json"); }

    public static void load() {
        try {
            Path f = file();
            if (!Files.exists(f)) { save(); return; }
            JsonObject o = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
            if (o.has("enabled")) enabled = o.get("enabled").getAsBoolean();
            if (o.has("entityDistance")) entityDistance = clamp(o.get("entityDistance").getAsInt(), 0, 512);
            if (o.has("itemDistance")) itemDistance = clamp(o.get("itemDistance").getAsInt(), 0, 512);
            if (o.has("particlesPerTick")) particlesPerTick = clamp(o.get("particlesPerTick").getAsInt(), 0, 10000);
            if (o.has("backgroundFps")) backgroundFps = clamp(o.get("backgroundFps").getAsInt(), 0, 260);
            if (o.has("minimizedFps")) minimizedFps = clamp(o.get("minimizedFps").getAsInt(), 1, 60);
        } catch (Exception e) {
            GenXPerformance.LOG.warn("Could not read genxperformance.json, using defaults", e);
        }
    }

    public static void save() {
        JsonObject o = new JsonObject();
        o.addProperty("enabled", enabled);
        o.addProperty("entityDistance", entityDistance);
        o.addProperty("itemDistance", itemDistance);
        o.addProperty("particlesPerTick", particlesPerTick);
        o.addProperty("backgroundFps", backgroundFps);
        o.addProperty("minimizedFps", minimizedFps);
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(o), StandardCharsets.UTF_8);
        } catch (Exception e) {
            GenXPerformance.LOG.warn("Could not save genxperformance.json", e);
        }
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
}
