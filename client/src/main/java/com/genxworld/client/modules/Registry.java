package com.genxworld.client.modules;

import com.genxworld.client.module.Modules;
import net.fabricmc.loader.api.FabricLoader;

/** Every built-in GenX mod, in one place. */
public final class Registry {
    private Registry() {}

    public static void registerAll() {
        // HUD
        Modules.register(new InfoHud.Fps());
        Modules.register(new InfoHud.Ping());
        Modules.register(new InfoHud.Memory());
        Modules.register(new InfoHud.Coordinates());
        Modules.register(new InfoHud.Speed());
        Modules.register(new InfoHud.DayCounter());
        Modules.register(new InfoHud.ServerAddress());
        Modules.register(new GearHud.ArmorHud());
        Modules.register(new GearHud.ToolWarning());
        Modules.register(new StatusHud.PotionHud());
        Modules.register(new StatusHud.BossBar());
        Modules.register(new StatusHud.BlockIndicator());
        Modules.register(new StatusHud.Saturation());
        // PvP
        Modules.register(new PvpHud.MouseStrokes());
        Modules.register(new PvpHud.ComboCounter());
        Modules.register(new InfoHud.TotemCounter());
        Modules.register(new TierTagger());
        // Camera
        Modules.register(new CameraMods.FreeLook());
        Modules.register(new CameraMods.Zoom());
        Modules.register(new CameraMods.ViewModel());
        // Visual
        Modules.register(new VisualMods.Fullbright());
        Modules.register(new VisualMods.Crosshair());
        Modules.register(new VisualMods.BlockOverlay());
        Modules.register(new VisualMods.Hitboxes());
        Modules.register(new VisualMods.DamageTint());
        Modules.register(new MotionBlur());
        // World
        Modules.register(new WorldMods.Waypoints());
        Modules.register(new WorldMods.TimeChanger());
        Modules.register(new WorldMods.WeatherChanger());
        Modules.register(new VisualMods.TntTimer());
        // Utility
        Modules.register(new UtilityMods.CustomChat());
        Modules.register(new UtilityMods.TabList());
        Modules.register(new UtilityMods.Scoreboard());
        Modules.register(new UtilityMods.UiScale());
        Modules.register(new ShulkerTooltip());
        // Performance (only when the GenX Performance mod is installed)
        if (FabricLoader.getInstance().isModLoaded("genxperformance")) Modules.register(new OptimizerModule());
    }
}
