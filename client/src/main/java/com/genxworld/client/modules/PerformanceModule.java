package com.genxworld.client.modules;

import com.genxworld.client.module.Category;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Setting;
import com.genxworld.perf.PerfConfig;
import net.minecraft.client.Minecraft;

/**
 * Mod-menu front end for the separate GenX Performance mod. Only registered when that
 * mod is installed (see Modules.init), so PerfConfig is never touched otherwise.
 */
public final class PerformanceModule extends Module {
    final Setting.Int entityDistance = add(new Setting.Int("Entity render distance", 64, 0, 256, 8, " blocks"));
    final Setting.Int itemDistance = add(new Setting.Int("Item render distance", 40, 0, 256, 8, " blocks"));
    final Setting.Int particles = add(new Setting.Int("Max new particles per tick", 250, 0, 2000, 50, ""));
    final Setting.Int backgroundFps = add(new Setting.Int("FPS when in background", 30, 0, 120, 5, " FPS"));

    public PerformanceModule() {
        super("genx_performance", "GenX Performance", Category.PERFORMANCE, "⚡",
            "Smoother gameplay: skips drawing far mobs and items (players are always drawn), limits particle storms, "
                + "and lowers FPS while the game is in the background. 0 turns a limit off.", true);
    }

    @Override public void onEnable() { PerfConfig.enabled = true; PerfConfig.save(); }
    @Override public void onDisable() { PerfConfig.enabled = false; PerfConfig.save(); }

    @Override
    public void onTick(Minecraft mc) {
        boolean changed = PerfConfig.entityDistance != entityDistance.v() || PerfConfig.itemDistance != itemDistance.v()
            || PerfConfig.particlesPerTick != particles.v() || PerfConfig.backgroundFps != backgroundFps.v();
        if (!changed) return;
        PerfConfig.entityDistance = entityDistance.v();
        PerfConfig.itemDistance = itemDistance.v();
        PerfConfig.particlesPerTick = particles.v();
        PerfConfig.backgroundFps = backgroundFps.v();
        PerfConfig.save();
    }
}
