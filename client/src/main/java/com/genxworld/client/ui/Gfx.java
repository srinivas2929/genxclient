package com.genxworld.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * Small drawing helpers. All texture calls live here so API changes touch one file.
 * Images are GUI sprites (assets/genxclient/textures/gui/sprites/*.png, stitched into
 * Minecraft's GUI atlas), drawn with blitSprite.
 */
public final class Gfx {
    private Gfx() {}

    public static final Identifier LOGO = Identifier.fromNamespaceAndPath("genxclient", "logo");
    public static final Identifier WORDMARK = Identifier.fromNamespaceAndPath("genxclient", "wordmark");
    public static final int WORDMARK_W = 164, WORDMARK_H = 32;

    public static void rect(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) { g.fill(x, y, x + w, y + h, color); }

    public static void outline(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    /** Rectangle with chamfered corners (looks rounded at Minecraft's pixel scale). */
    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.fill(x + 2, y, x + w - 2, y + h, color);
        g.fill(x, y + 2, x + 2, y + h - 2, color);
        g.fill(x + w - 2, y + 2, x + w, y + h - 2, color);
        g.fill(x + 1, y + 1, x + 2, y + 2, color);
        g.fill(x + w - 2, y + 1, x + w - 1, y + 2, color);
        g.fill(x + 1, y + h - 2, x + 2, y + h - 1, color);
        g.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, color);
    }

    public static void text(GuiGraphicsExtractor g, String s, int x, int y, int color) { g.text(font(), s, x, y, color, false); }
    public static void textShadow(GuiGraphicsExtractor g, String s, int x, int y, int color) { g.text(font(), s, x, y, color, true); }
    public static void centered(GuiGraphicsExtractor g, String s, int cx, int y, int color) { g.text(font(), s, cx - font().width(s) / 2, y, color, false); }

    public static void logo(GuiGraphicsExtractor g, int x, int y, int size) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, LOGO, x, y, size, size);
    }

    public static void wordmark(GuiGraphicsExtractor g, int x, int y, int w) {
        int h = Math.round(w * WORDMARK_H / (float) WORDMARK_W);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, WORDMARK, x, y, w, h);
    }

    /** "GENX CLIENT" watermark in the bottom-right corner, like other clients' branding. */
    public static void watermark(GuiGraphicsExtractor g, int screenW, int screenH) {
        int w = 120;
        int h = Math.round(w * WORDMARK_H / (float) WORDMARK_W);
        wordmark(g, screenW - w - 6, screenH - h - 4, w);
    }

    public static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    public static Font font() { return Minecraft.getInstance().font; }

    public static int lerpColor(int a, int b, float t) {
        int aa = a >>> 24, ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
        int ba = b >>> 24, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return (int) (aa + (ba - aa) * t) << 24 | (int) (ar + (br - ar) * t) << 16 | (int) (ag + (bg - ag) * t) << 8 | (int) (ab + (bb - ab) * t);
    }
}
