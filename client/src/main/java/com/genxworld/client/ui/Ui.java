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

    static int scale() { return Math.max(1, Minecraft.getInstance().getWindow().getGuiScale()); }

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

    /** Box (square corners, like the rest of Minecraft's UI). The radius is ignored. */
    public static void round(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int color) {
        rect(g, x, y, w, h, color);
    }

    /** Rounded outline of thickness {@code t} GUI px (drawn as two rounded fills). */
    public static void roundOutline(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float t, int color, int inner) {
        round(g, x, y, w, h, r, color);
        round(g, x + t, y + t, w - 2 * t, h - 2 * t, Math.max(0, r - t), inner);
    }

    /** Box with a 1-pixel border. */
    public static void hairline(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int color, int fill) {
        rect(g, x, y, w, h, color);
        rect(g, x + 1, y + 1, w - 2, h - 2, fill);
    }

    /** Drop shadow (flat, one pixel offset). */
    public static void shadow(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float spread, int alpha) {
        rect(g, x + 2, y + 2, w, h, (Math.min(255, alpha / 2) << 24));
    }

    public static void circleFill(GuiGraphicsExtractor g, float cx, float cy, float radius, int color) {
        rect(g, cx - radius, cy - radius, radius * 2, radius * 2, color);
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

    // ------------------------------------------------------------------ text (the normal Minecraft font)

    public static final float SMALL = 9f, BODY = 9f, TITLE = 9f, BIG = 9f;

    private static net.minecraft.client.gui.Font font() { return Minecraft.getInstance().font; }

    public static void text(GuiGraphicsExtractor g, String s, float x, float y, float size, int color) {
        g.text(font(), s, Math.round(x), Math.round(y) + 1, color, false);
    }

    public static void bold(GuiGraphicsExtractor g, String s, float x, float y, float size, int color) { text(g, s, x, y, size, color); }

    public static void centered(GuiGraphicsExtractor g, String s, float cx, float y, float size, int color, boolean bold) {
        text(g, s, cx - width(s, size) / 2f, y, size, color);
    }

    public static float width(String s, float size) { return font().width(s); }
    public static float widthBold(String s, float size) { return font().width(s); }
    public static float lineH(float size) { return 10f; }

    /** Cuts {@code s} to fit {@code maxW} GUI pixels, adding "..." if needed. */
    public static String ellipsize(String s, float size, float maxW, boolean bold) {
        if (width(s, size) <= maxW) return s;
        String dots = "...";
        int n = s.length();
        while (n > 0 && width(s.substring(0, n) + dots, size) > maxW) n--;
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
