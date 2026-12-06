package com.genxworld.client.config;

import com.genxworld.client.GenXClient;
import com.genxworld.client.module.HudModule;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Modules;
import com.genxworld.client.module.Setting;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Saves mod on/off states, settings and HUD layout to config/genxclient.json. The file from
 * older GenX Client versions is backed up once (genxclient.json.bak-v1) before it is replaced.
 */
public final class ConfigStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int VERSION = 2;
    public static boolean animations = true;

    private ConfigStore() {}

    public static int menuKey() { return Modules.clientSettings().menuKey.code(); }

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("genxclient.json"); }

    public static void load() {
        Path f = file();
        try {
            if (Files.exists(f)) {
                JsonObject root = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
                int ver = root.has("version") ? root.get("version").getAsInt() : 1;
                if (ver < VERSION) {
                    Path bak = f.resolveSibling("genxclient.json.bak-v" + ver);
                    if (!Files.exists(bak)) Files.copy(f, bak);
                    GenXClient.LOG.info("Old GenX Client config backed up to {}; starting with new defaults", bak.getFileName());
                } else {
                    read(root);
                }
            }
        } catch (Exception e) {
            GenXClient.LOG.error("Could not read {}, using defaults", f, e);
        }
        for (Module m : Modules.all()) if (!loaded.contains(m)) m.loadEnabled(m.defaultOn());
        animations = Modules.clientSettings().animations.on();
    }

    private static final java.util.Set<Module> loaded = new java.util.HashSet<>();

    private static void read(JsonObject root) {
        JsonObject mods = root.has("modules") ? root.getAsJsonObject("modules") : new JsonObject();
        for (Module m : Modules.all()) {
            if (!mods.has(m.id)) continue;
            JsonObject o = mods.getAsJsonObject(m.id);
            JsonObject s = o.has("settings") ? o.getAsJsonObject("settings") : new JsonObject();
            for (Setting<?> st : m.settings) {
                try { st.fromJson(s.get(st.key())); } catch (Exception ignored) {}
            }
            if (o.has("favourite")) m.favourite = o.get("favourite").getAsBoolean();
            if (m instanceof HudModule h && o.has("x")) {
                h.placed = o.has("placed") && o.get("placed").getAsBoolean();
                if (h.placed) { h.x = o.get("x").getAsDouble(); h.y = o.get("y").getAsDouble(); }
            }
            m.loadEnabled(o.has("enabled") ? o.get("enabled").getAsBoolean() : m.defaultOn());
            loaded.add(m);
        }
    }

    public static void save() {
        animations = Modules.clientSettings().animations.on();
        JsonObject root = new JsonObject();
        root.addProperty("version", VERSION);
        JsonObject mods = new JsonObject();
        for (Module m : Modules.all()) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.isEnabled());
            if (m.favourite) o.addProperty("favourite", true);
            if (m instanceof HudModule h) { o.addProperty("x", h.x); o.addProperty("y", h.y); o.addProperty("placed", h.placed); }
            JsonObject s = new JsonObject();
            for (Setting<?> st : m.settings) { JsonElement e = st.toJson(); if (e != null) s.add(st.key(), e); }
            o.add("settings", s);
            mods.add(m.id, o);
        }
        root.add("modules", mods);
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling("genxclient.json.tmp");
            Files.writeString(tmp, GSON.toJson(root), StandardCharsets.UTF_8);
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception e) {
            GenXClient.LOG.error("Could not save GenX Client config", e);
        }
    }
}
