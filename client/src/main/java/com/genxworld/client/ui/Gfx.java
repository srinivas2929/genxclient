package com.genxworld.client.ui;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;

import java.io.InputStream;

/**
 * Small drawing helpers. All texture calls live here so API changes touch one file.
 * Without Fabric API, Fabric Loader does not add a mod's assets/ to Minecraft's resource
 * manager, so our images are read straight from the jar and registered as dynamic textures.
 */
public final class Gfx {
    private Gfx() {}

    public static final Identifier LOGO = Identifier.fromNamespaceAndPath("genxclient", "dynamic/logo");
    public static final Identifier WORDMARK = Identifier.fromNamespaceAndPath("genxclient", "dynamic/wordmark");
    private static boolean texturesLoaded, texturesFailed;

    /** Register the GenX images once (render thread). */
    private static boolean textures() {
        if (texturesLoaded) return true;
        if (texturesFailed) return false;
        try {
            TextureManager tm = Minecraft.getInstance().getTextureManager();
            register(tm, LOGO, "/assets/genxclient/textures/gui/logo.png");
            register(tm, WORDMARK, "/assets/genxclient/textures/gui/wordmark.png");
            texturesLoaded = true;
        } catch (Throwable t) {
            texturesFailed = true;
            com.genxworld.client.GenXClient.LOG.warn("Could not load GenX textures", t);
        }
        return texturesLoaded;
    }

    private static void register(TextureManager tm, Identifier id, String path) throws java.io.IOException {
        try (InputStream in = Gfx.class.getResourceAsStream(path)) {
            if (in == null) throw new java.io.FileNotFoundException(path);
            NativeImage img = NativeImage.read(in);
            tm.register(id, new DynamicTexture(id::toString, img));
        }
    }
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
        if (!textures()) { g.fill(x, y, x + size, y + size, Theme.ACCENT); return; }
        g.blit(RenderPipelines.GUI_TEXTURED, LOGO, x, y, 0f, 0f, size, size, 64, 64, 64, 64);
    }

    public static void wordmark(GuiGraphicsExtractor g, int x, int y, int w) {
        int h = Math.round(w * WORDMARK_H / (float) WORDMARK_W);
        if (!textures()) return;
        g.blit(RenderPipelines.GUI_TEXTURED, WORDMARK, x, y, 0f, 0f, w, h, WORDMARK_W, WORDMARK_H, WORDMARK_W, WORDMARK_H);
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
