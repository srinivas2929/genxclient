package com.genxworld.client.module;

import com.genxworld.client.modules.Registry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Registry of every built-in mod. */
public final class Modules {
    private static final Map<Class<?>, Module> BY_CLASS = new LinkedHashMap<>();
    private static final List<Module> ALL = new ArrayList<>();
    private static final List<Module> VISIBLE = new ArrayList<>();
    private static final List<HudModule> HUD = new ArrayList<>();
    private static ClientSettings client;

    private Modules() {}

    public static void init() {
        if (!ALL.isEmpty()) return;
        client = register(new ClientSettings());
        Registry.registerAll();
        for (Module m : ALL) if (m != client) VISIBLE.add(m);
        VISIBLE.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
    }

    public static <T extends Module> T register(T m) {
        BY_CLASS.put(m.getClass(), m);
        ALL.add(m);
        if (m instanceof HudModule h) HUD.add(h);
        return m;
    }

    @SuppressWarnings("unchecked")
    public static <T extends Module> T get(Class<T> c) { return (T) BY_CLASS.get(c); }

    /** Null-safe "is this mod on?" for mixins. */
    public static boolean on(Class<? extends Module> c) {
        Module m = BY_CLASS.get(c);
        return m != null && m.isEnabled();
    }

    /** Every mod including the hidden client-settings page (for saving). */
    public static List<Module> all() { return Collections.unmodifiableList(ALL); }
    /** Mods shown in the menu, sorted by name. */
    public static List<Module> visible() { return Collections.unmodifiableList(VISIBLE); }
    public static List<HudModule> hud() { return Collections.unmodifiableList(HUD); }
    public static ClientSettings clientSettings() { return client; }
}
