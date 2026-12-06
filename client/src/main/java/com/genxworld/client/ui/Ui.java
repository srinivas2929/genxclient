package com.genxworld.client.ui;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * Drawing helpers for the GenX menus. Shapes are drawn in real screen pixels (not GUI
 * pixels) so rounded corners are smooth (anti-aliased circle masks) at every GUI scale.
 * All coordinates passed in are GUI pixels (floats are fine).
 */
public final class Ui {
    private Ui() {}

    private static final Map<Integer, Identifier> CIRCLES = new HashMap<>();
    private static int gs;

    static int scale() { return UiFont.guiScale(); }

    // ------------------------------------------------------------------ rectangles

    public static void rect(GuiGraphicsExtractor g, float x, float y, float w, float h, int color) {
        if ((color >>> 24) == 0 || w <= 0 || h <= 0) return;
        int s = scale();
        var pose = g.pose();
        pose.pushMatrix();
        pose.scale(1f / s, 1f / s);
        int x0 = Math.round(x * s), y0 = Math.round(y * s), x1 = Math.round((x + w) * s), y1 = Math.round((y + h) * s);
        g.fill(x0, y0, x1, y1, color);
        pose.popMatrix();
    }

    /** Rounded rectangle; {@code r} is the corner radius in GUI pixels. */
    public static void round(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int color) {
        if ((color >>> 24) == 0 || w <= 0 || h <= 0) return;
        int s = scale();
        int x0 = Math.round(x * s), y0 = Math.round(y * s), x1 = Math.round((x + w) * s), y1 = Math.round((y + h) * s);
        int R = Math.min(Math.round(r * s), Math.min((x1 - x0) / 2, (y1 - y0) / 2));
        var pose = g.pose();
        pose.pushMatrix();
        pose.scale(1f / s, 1f / s);
        if (R <= 0) { g.fill(x0, y0, x1, y1, color); pose.popMatrix(); return; }
        g.fill(x0 + R, y0, x1 - R, y1, color);
        g.fill(x0, y0 + R, x0 + R, y1 - R, color);
        g.fill(x1 - R, y0 + R, x1, y1 - R, color);
        Identifier c = circle(R);
        int T = 2 * R;
        g.blit(RenderPipelines.GUI_TEXTURED, c, x0, y0, 0, 0, R, R, R, R, T, T, color);
        g.blit(RenderPipelines.GUI_TEXTURED, c, x1 - R, y0, R, 0, R, R, R, R, T, T, color);
        g.blit(RenderPipelines.GUI_TEXTURED, c, x0, y1 - R, 0, R, R, R, R, R, T, T, color);
        g.blit(RenderPipelines.GUI_TEXTURED, c, x1 - R, y1 - R, R, R, R, R, R, R, T, T, color);
        pose.popMatrix();
    }

    /** Rounded outline of thickness {@code t} GUI px (drawn as two rounded fills). */
    public static void roundOutline(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float t, int color, int inner) {
        round(g, x, y, w, h, r, color);
        round(g, x + t, y + t, w - 2 * t, h - 2 * t, Math.max(0, r - t), inner);
    }

    /** A 1-screen-pixel border (hairline) with rounded corners, drawn over an existing fill. */
    public static void hairline(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int color, int fill) {
        float px = 1f / scale();
        round(g, x, y, w, h, r, color);
        round(g, x + px, y + px, w - 2 * px, h - 2 * px, Math.max(0, r - px), fill);
    }

    /** Soft drop shadow under a rounded box. */
    public static void shadow(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float spread, int alpha) {
        int steps = 6;
        for (int i = steps; i >= 1; i--) {
            float e = spread * i / steps;
            int a = Math.round(alpha * (1f - i / (float) (steps + 1)) / steps * 2.2f);
            round(g, x - e, y - e + spread * 0.35f, w + 2 * e, h + 2 * e, r + e, (Math.min(255, a) << 24));
        }
    }

    public static void circleFill(GuiGraphicsExtractor g, float cx, float cy, float radius, int color) {
        round(g, cx - radius, cy - radius, radius * 2, radius * 2, radius, color);
    }

    /** Horizontal gradient (left colour to right colour), drawn as 1-pixel strips. */
    public static void hGradient(GuiGraphicsExtractor g, float x, float y, float w, float h, int left, int right) {
        int s = scale();
        var pose = g.pose();
        pose.pushMatrix();
        pose.scale(1f / s, 1f / s);
        int x0 = Math.round(x * s), y0 = Math.round(y * s), x1 = Math.round((x + w) * s), y1 = Math.round((y + h) * s);
        int n = Math.max(1, x1 - x0);
        for (int i = 0; i < n; i++) g.fill(x0 + i, y0, x0 + i + 1, y1, Theme.mix(left, right, i / (float) (n - 1 == 0 ? 1 : n - 1)));
        pose.popMatrix();
    }

    public static void vGradient(GuiGraphicsExtractor g, float x, float y, float w, float h, int top, int bottom) {
        int s = scale();
        var pose = g.pose();
        pose.pushMatrix();
        pose.scale(1f / s, 1f / s);
        g.fillGradient(Math.round(x * s), Math.round(y * s), Math.round((x + w) * s), Math.round((y + h) * s), top, bottom);
        pose.popMatrix();
    }

    private static Identifier circle(int R) {
        Identifier id = CIRCLES.get(R);
        if (id != null) return id;
        int T = 2 * R;
        NativeImage img = new NativeImage(T, T, true);
        float c = R;   // centre at (R, R)
        int ss = 4;
        for (int py = 0; py < T; py++) {
            for (int px = 0; px < T; px++) {
                int hit = 0;
                for (int sy = 0; sy < ss; sy++) for (int sx = 0; sx < ss; sx++) {
                    float fx = px + (sx + 0.5f) / ss - c, fy = py + (sy + 0.5f) / ss - c;
                    if (fx * fx + fy * fy <= (float) R * R) hit++;
                }
                int a = hit * 255 / (ss * ss);
                img.setPixel(px, py, (a << 24) | 0xFFFFFF);
            }
        }
        id = Identifier.fromNamespaceAndPath("genxclient", "dynamic/circle_" + R);
        DynamicTexture tex = new DynamicTexture(id::toString, img);
        Minecraft.getInstance().getTextureManager().register(id, tex);
        tex.upload();
        CIRCLES.put(R, id);
        return id;
    }

    // ------------------------------------------------------------------ text shortcuts

    public static final float SMALL = 7f, BODY = 8.5f, TITLE = 11f, BIG = 14f;

    public static void text(GuiGraphicsExtractor g, String s, float x, float y, float size, int color) {
        UiFont.draw(g, s, x, y, size, color, UiFont.Weight.MEDIUM);
    }

    public static void bold(GuiGraphicsExtractor g, String s, float x, float y, float size, int color) {
        UiFont.draw(g, s, x, y, size, color, UiFont.Weight.SEMIBOLD);
    }

    public static void centered(GuiGraphicsExtractor g, String s, float cx, float y, float size, int color, boolean bold) {
        UiFont.Weight w = bold ? UiFont.Weight.SEMIBOLD : UiFont.Weight.MEDIUM;
        UiFont.draw(g, s, cx - UiFont.width(s, size, w) / 2f, y, size, color, w);
    }

    public static float width(String s, float size) { return UiFont.width(s, size, UiFont.Weight.MEDIUM); }
    public static float widthBold(String s, float size) { return UiFont.width(s, size, UiFont.Weight.SEMIBOLD); }
    public static float lineH(float size) { return UiFont.lineHeight(size); }

    /** Cuts {@code s} to fit {@code maxW} GUI pixels, adding "..." if needed. */
    public static String ellipsize(String s, float size, float maxW, boolean bold) {
        UiFont.Weight w = bold ? UiFont.Weight.SEMIBOLD : UiFont.Weight.MEDIUM;
        if (UiFont.width(s, size, w) <= maxW) return s;
        String dots = "...";
        int n = s.length();
        while (n > 0 && UiFont.width(s.substring(0, n) + dots, size, w) > maxW) n--;
        return s.substring(0, n).trim() + dots;
    }

    /** Word-wraps {@code s} into lines no wider than {@code maxW}. */
    public static java.util.List<String> wrap(String s, float size, float maxW) {
        java.util.List<String> out = new java.util.ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : s.split(" ")) {
            String test = line.length() == 0 ? word : line + " " + word;
            if (width(test, size) > maxW && line.length() > 0) { out.add(line.toString()); line = new StringBuilder(word); }
            else line = new StringBuilder(test);
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    public static boolean inside(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    /** Frame-rate independent approach of {@code cur} towards {@code target}. */
    public static float approach(float cur, float target, float speed) {
        float dt = Anim.delta();
        float k = 1f - (float) Math.exp(-speed * dt);
        float v = cur + (target - cur) * k;
        return Math.abs(v - target) < 0.001f ? target : v;
    }
}
