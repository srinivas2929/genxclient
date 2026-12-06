package com.genxworld.client.ui;

import com.genxworld.client.module.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;

/** Small pixel icons for the mod menu, and a Minecraft item picture for every mod card. */
public final class Icons {
    private Icons() {}

    private static final Map<String, Item> ITEMS = new HashMap<>();
    static {
        ITEMS.put("fps", Items.CLOCK);
        ITEMS.put("ping", Items.REPEATER);
        ITEMS.put("memory", Items.CHEST);
        ITEMS.put("coordinates", Items.COMPASS);
        ITEMS.put("speed", Items.SUGAR);
        ITEMS.put("day_counter", Items.DAYLIGHT_DETECTOR);
        ITEMS.put("server_address", Items.NAME_TAG);
        ITEMS.put("armor_hud", Items.DIAMOND_CHESTPLATE);
        ITEMS.put("tool_warning", Items.ANVIL);
        ITEMS.put("potion_hud", Items.POTION);
        ITEMS.put("boss_bar", Items.DRAGON_HEAD);
        ITEMS.put("block_indicator", Items.GRASS_BLOCK);
        ITEMS.put("saturation", Items.COOKED_BEEF);
        ITEMS.put("mouse_strokes", Items.STONE_BUTTON);
        ITEMS.put("combo_counter", Items.IRON_SWORD);
        ITEMS.put("totem_counter", Items.TOTEM_OF_UNDYING);
        ITEMS.put("tier_tagger", Items.DIAMOND_SWORD);
        ITEMS.put("free_look", Items.ENDER_EYE);
        ITEMS.put("zoom", Items.SPYGLASS);
        ITEMS.put("view_model", Items.STICK);
        ITEMS.put("fullbright", Items.TORCH);
        ITEMS.put("crosshair", Items.TARGET);
        ITEMS.put("block_overlay", Items.GLASS);
        ITEMS.put("hitboxes", Items.ARMOR_STAND);
        ITEMS.put("damage_tint", Items.REDSTONE_BLOCK);
        ITEMS.put("motion_blur", Items.FEATHER);
        ITEMS.put("waypoints", Items.RECOVERY_COMPASS);
        ITEMS.put("time_changer", Items.CLOCK);
        ITEMS.put("weather_changer", Items.WATER_BUCKET);
        ITEMS.put("tnt_timer", Items.TNT);
        ITEMS.put("custom_chat", Items.WRITABLE_BOOK);
        ITEMS.put("tab_list", Items.BOOK);
        ITEMS.put("scoreboard", Items.PAPER);
        ITEMS.put("ui_scale", Items.ITEM_FRAME);
        ITEMS.put("shulker_tooltip", Items.SHULKER_BOX);
        ITEMS.put("genx_optimizer", Items.REDSTONE);
    }

    private static boolean logged;

    /** The picture in the middle of a mod card. */
    public static void module(GuiGraphicsExtractor g, Module m, float cx, float cy, boolean on) {
        Item it = ITEMS.get(m.id);
        if (it != null) {
            var pose = g.pose();
            pose.pushMatrix();
            try {
                pose.translate(cx - 16, cy - 16);
                pose.scale(2f, 2f);
                g.fakeItem(new ItemStack(it), 0, 0);
                return;
            } catch (Throwable t) {
                if (!logged) { logged = true; com.genxworld.client.GenXClient.LOG.warn("Mod menu item picture failed", t); }
            } finally {
                pose.popMatrix();
            }
        }
        String s = m.icon;
        int w = Minecraft.getInstance().font.width(s);
        g.text(Minecraft.getInstance().font, s, Math.round(cx - w / 2f), Math.round(cy - 4), on ? Theme.ACCENT : Theme.FG2, false);
    }

    private static void px(GuiGraphicsExtractor g, float x, float y, int w, int h, int c) {
        g.fill(Math.round(x), Math.round(y), Math.round(x) + w, Math.round(y) + h, c);
    }

    /** 2x2 squares (the "mod menu" mark). */
    public static void grid(GuiGraphicsExtractor g, float x, float y, int c) {
        px(g, x, y, 3, 3, c); px(g, x + 4, y, 3, 3, c); px(g, x, y + 4, 3, 3, c); px(g, x + 4, y + 4, 3, 3, c);
    }

    public static void gear(GuiGraphicsExtractor g, float cx, float cy, int c) {
        float x = cx - 4, y = cy - 4;
        px(g, x + 3, y, 2, 1, c); px(g, x + 3, y + 7, 2, 1, c); px(g, x, y + 3, 1, 2, c); px(g, x + 7, y + 3, 1, 2, c);
        px(g, x + 1, y + 1, 6, 6, c);
        px(g, x + 3, y + 3, 2, 2, 0xFF1B1B1B);
    }

    public static void layout(GuiGraphicsExtractor g, float x, float y, int c) {
        px(g, x, y, 4, 10, c); px(g, x + 5, y, 5, 4, c); px(g, x + 5, y + 5, 5, 5, c);
    }

    public static void pin(GuiGraphicsExtractor g, float cx, float cy, int c) {
        float x = cx - 3, y = cy - 5;
        px(g, x + 1, y, 4, 1, c); px(g, x, y + 1, 6, 4, c); px(g, x + 1, y + 5, 4, 2, c); px(g, x + 2, y + 7, 2, 2, c);
        px(g, x + 2, y + 2, 2, 2, 0xFF1B1B1B);
    }

    public static void cross(GuiGraphicsExtractor g, float cx, float cy, int c) {
        for (int i = -3; i <= 3; i++) { px(g, cx + i, cy + i, 1, 1, c); px(g, cx + i, cy - i, 1, 1, c); }
    }
}
