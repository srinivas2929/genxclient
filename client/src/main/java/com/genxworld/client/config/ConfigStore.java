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
import com.mojang.blaze3d.platform.InputConstants;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Persists module states, settings and HUD layout to config/genxclient.json. */
public final class ConfigStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static int menuKey = InputConstants.KEY_RSHIFT;
    public static boolean customServerScreen = true;
    public static boolean pauseMenuExtras = true;

    private ConfigStore() {}

    public static int menuKey() { return menuKey; }
    public static void setMenuKey(int k) { menuKey = k; GenXClient.markDirty(); }

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("genxclient.json"); }

    public static void load() {
        Path f = file();
        if (!Files.exists(f)) {
            for (Module m : Modules.all()) if (m.isEnabled()) m.loadEnabled(true);
            return;
        }
        try {
            JsonObject root = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
            if (root.has("menuKey")) menuKey = root.get("menuKey").getAsInt();
            if (root.has("customServerScreen")) customServerScreen = root.get("customServerScreen").getAsBoolean();
            if (root.has("pauseMenuExtras")) pauseMenuExtras = root.get("pauseMenuExtras").getAsBoolean();
            JsonObject mods = root.has("modules") ? root.getAsJsonObject("modules") : new JsonObject();
            for (Module m : Modules.all()) {
                JsonObject o = mods.has(m.id) ? mods.getAsJsonObject(m.id) : null;
                if (o == null) { if (m.isEnabled()) m.loadEnabled(true); continue; }
                JsonObject s = o.has("settings") ? o.getAsJsonObject("settings") : new JsonObject();
                for (Setting<?> st : m.settings) st.fromJson(s.get(st.name));
                if (o.has("favourite")) m.favourite = o.get("favourite").getAsBoolean();
                if (m instanceof HudModule h && o.has("x")) { h.x = o.get("x").getAsDouble(); h.y = o.get("y").getAsDouble(); }
                m.loadEnabled(o.has("enabled") ? o.get("enabled").getAsBoolean() : m.defaultOn());
            }
        } catch (Exception e) {
            GenXClient.LOG.error("Could not read {}, using defaults", f, e);
        }
    }

    public static void save() {
        JsonObject root = new JsonObject();
        root.addProperty("menuKey", menuKey);
        root.addProperty("customServerScreen", customServerScreen);
        root.addProperty("pauseMenuExtras", pauseMenuExtras);
        JsonObject mods = new JsonObject();
        for (Module m : Modules.all()) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.isEnabled());
            o.addProperty("favourite", m.favourite);
            if (m instanceof HudModule h) { o.addProperty("x", h.x); o.addProperty("y", h.y); }
            JsonObject s = new JsonObject();
            for (Setting<?> st : m.settings) { JsonElement e = st.toJson(); s.add(st.name, e); }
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
