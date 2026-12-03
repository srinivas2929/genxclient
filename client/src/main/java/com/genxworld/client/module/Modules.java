package com.genxworld.client.module;

import com.genxworld.client.modules.HudModules;
import com.genxworld.client.modules.PvpModules;
import com.genxworld.client.modules.UtilityModules;
import com.genxworld.client.modules.VisualModules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Registry of every built-in module. */
public final class Modules {
    private static final Map<Class<?>, Module> BY_CLASS = new LinkedHashMap<>();
    private static final List<Module> ALL = new ArrayList<>();
    private static final List<HudModule> HUD = new ArrayList<>();

    private Modules() {}

    public static void init() {
        if (!ALL.isEmpty()) return;
        HudModules.register();
        PvpModules.register();
        VisualModules.register();
        UtilityModules.register();
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("genxperformance")) {
            register(new com.genxworld.client.modules.PerformanceModule());
        }
        ALL.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
    }

    public static <T extends Module> T register(T m) {
        BY_CLASS.put(m.getClass(), m);
        ALL.add(m);
        if (m instanceof HudModule h) HUD.add(h);
        return m;
    }

    @SuppressWarnings("unchecked")
    public static <T extends Module> T get(Class<T> c) { return (T) BY_CLASS.get(c); }

    /** Null-safe "is this module on?" used by mixins. */
    public static boolean on(Class<? extends Module> c) {
        Module m = BY_CLASS.get(c);
        return m != null && m.isEnabled();
    }

    public static List<Module> all() { return Collections.unmodifiableList(ALL); }
    public static List<HudModule> hud() { return Collections.unmodifiableList(HUD); }
}
