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
}
