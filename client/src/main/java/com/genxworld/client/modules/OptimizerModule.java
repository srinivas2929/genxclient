package com.genxworld.client.modules;

import com.genxworld.client.module.Category;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Setting;
import com.genxworld.perf.PerfConfig;
import net.minecraft.client.Minecraft;

/**
 * Mod-menu page for the separate GenX Performance mod (the GenX Optimizer). Only registered
 * when that mod is installed, so PerfConfig is never touched otherwise.
 */
public final class OptimizerModule extends Module {
    final Setting.Num entityDistance = add(new Setting.Num("Mob draw distance", 64, 0, 256, 8, " blocks")
        .help("Mobs and animals further away than this are not drawn (players always are). 0 = no limit."));
    final Setting.Num itemDistance = add(new Setting.Num("Item draw distance", 40, 0, 256, 8, " blocks")
        .help("Dropped items and XP orbs further away than this are not drawn. 0 = no limit."));
    final Setting.Num particles = add(new Setting.Num("Particle limit", 250, 0, 2000, 50, " per tick")
        .help("Stops huge bursts of particles (TNT, farms, big fights) from slowing the game. 0 = no limit."));
    final Setting.Num backgroundFps = add(new Setting.Num("FPS when in background", 30, 0, 120, 5, " FPS")
        .help("Lowers the frame rate while you are in another window, so your PC stays cool. 0 = no limit."));

    public OptimizerModule() {
        super("genx_optimizer", "GenX Optimizer", Category.PERFORMANCE, "OPT",
            "Makes the game smoother: skips far-away mobs and items, limits particle storms and lowers FPS in the background.", true);
    }

    @Override public void onEnable() { PerfConfig.enabled = true; PerfConfig.save(); }
    @Override public void onDisable() { PerfConfig.enabled = false; PerfConfig.save(); }

    @Override public void onTick(Minecraft mc) {
        boolean changed = PerfConfig.entityDistance != entityDistance.i() || PerfConfig.itemDistance != itemDistance.i()
            || PerfConfig.particlesPerTick != particles.i() || PerfConfig.backgroundFps != backgroundFps.i();
        if (!changed) return;
        PerfConfig.entityDistance = entityDistance.i();
        PerfConfig.itemDistance = itemDistance.i();
        PerfConfig.particlesPerTick = particles.i();
        PerfConfig.backgroundFps = backgroundFps.i();
        PerfConfig.save();
    }
}
