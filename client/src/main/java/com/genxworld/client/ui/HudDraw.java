package com.genxworld.client.ui;

import com.genxworld.client.module.HudModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Drawing helpers for HUD mods. HUD text uses the normal Minecraft font so it fits the game. */
public final class HudDraw {
    public final GuiGraphicsExtractor g;
    public final HudModule m;
    public final Font font;
    public static final int PAD_X = 4, PAD_Y = 3;

    public HudDraw(GuiGraphicsExtractor g, HudModule m) {
        this.g = g; this.m = m; this.font = Minecraft.getInstance().font;
    }

    public int color() { return m.textColor.argb(); }
    public int width(String s) { return font.width(s); }
    public int width(Component c) { return font.width(c); }

    public void text(String s, int x, int y) { g.text(font, s, x, y, color(), m.textShadow.on()); }
    public void text(String s, int x, int y, int color) { g.text(font, s, x, y, color, m.textShadow.on()); }
    public void text(Component c, int x, int y, int color) { g.text(font, c, x, y, color, m.textShadow.on()); }

    /** The element's background box (if switched on). */
    public void box(int x, int y, int w, int h) {
        if (m.background.on()) g.fill(x, y, x + w, y + h, m.backgroundColor.argb());
    }

    /** One line of text in a padded box; returns its size. */
    public int[] textBox(String s) {
        int w = font.width(s) + 2 * PAD_X, h = 8 + 2 * PAD_Y + 1;
        box(0, 0, w, h);
        text(s, PAD_X, PAD_Y + 1);
        return new int[]{w, h};
    }

    /** "Label: value" in a padded box, with the label in the text colour and the value white-ish. */
    public int[] labelBox(String label, String value, int valueColor) {
        int w = font.width(label) + font.width(value) + 2 * PAD_X, h = 8 + 2 * PAD_Y + 1;
        box(0, 0, w, h);
        text(label, PAD_X, PAD_Y + 1);
        text(value, PAD_X + font.width(label), PAD_Y + 1, valueColor);
        return new int[]{w, h};
    }

    /** Several lines (left aligned) in one box. */
    public int[] lines(List<String> lines) {
        int w = 0;
        for (String l : lines) w = Math.max(w, font.width(l));
        w += 2 * PAD_X;
        int h = lines.size() * 10 + 2 * PAD_Y - 1;
        box(0, 0, w, h);
        int y = PAD_Y + 1;
        for (String l : lines) { text(l, PAD_X, y); y += 10; }
        return new int[]{w, h};
    }

    /** Item pictures need a loaded world; outside one (title-screen preview) a placeholder is drawn. */
    public void item(ItemStack st, int x, int y) {
        if (Minecraft.getInstance().level == null) { g.fill(x + 2, y + 2, x + 14, y + 14, 0x60FFFFFF); return; }
        try { g.item(st, x, y); } catch (Throwable t) { g.fill(x + 2, y + 2, x + 14, y + 14, 0x60FFFFFF); }
    }
    public void itemDecorations(ItemStack st, int x, int y) {
        if (Minecraft.getInstance().level == null) return;
        try { g.itemDecorations(font, st, x, y); } catch (Throwable ignored) {}
    }
}
