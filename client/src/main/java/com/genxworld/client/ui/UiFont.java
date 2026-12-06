package com.genxworld.client.ui;

import com.genxworld.client.GenXClient;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Smooth text for the GenX menus: the Inter font (bundled, OFL) is rasterised with Java2D
 * at the real screen pixel size, packed into atlas textures and drawn 1:1, so it is crisp
 * at every GUI scale. If anything fails (no AWT, odd GPU), menus fall back to the
 * Minecraft font automatically.
 */
public final class UiFont {
    public enum Weight { MEDIUM("Inter-Medium.ttf"), SEMIBOLD("Inter-SemiBold.ttf");
        final String file; Weight(String f) { file = f; } }

    private static final Map<Weight, Font> BASE = new HashMap<>();
    private static final Map<String, Sheet> SHEETS = new HashMap<>();
    private static boolean failed;
    private static int sheetCounter;

    private UiFont() {}

    public static boolean available() {
        if (failed) return false;
        try {
            if (BASE.isEmpty()) {
                System.setProperty("java.awt.headless", "true");
                for (Weight w : Weight.values()) BASE.put(w, load(w.file));
            }
            return true;
        } catch (Throwable t) {
            failed = true;
            GenXClient.LOG.warn("Smooth menu font unavailable, using the Minecraft font", t);
            return false;
        }
    }

    private static Font load(String file) throws IOException, FontFormatException {
        try (InputStream in = UiFont.class.getResourceAsStream("/assets/genxclient/font/" + file)) {
            if (in == null) throw new IOException("missing font " + file);
            return Font.createFont(Font.TRUETYPE_FONT, in);
        }
    }

    static int guiScale() { return Math.max(1, Minecraft.getInstance().getWindow().getGuiScale()); }

    /** Width of {@code s} in GUI pixels at text size {@code size} (GUI pixels). */
    public static float width(String s, float size, Weight w) {
        if (!available()) return Minecraft.getInstance().font.width(s) * size / 9f;
        Sheet sh = sheet(size, w);
        float px = 0;
        for (int i = 0; i < s.length(); i++) px += sh.glyph(s.charAt(i)).advance;
        return px / sh.scale;
    }

    /** Height of one line in GUI pixels. */
    public static float lineHeight(float size) { return size * 1.25f; }

    /**
     * Draws text with its top-left at (x, y) in GUI pixels. The glyph box is
     * {@link #lineHeight(float)} tall with the text optically centred in it.
     */
    public static void draw(GuiGraphicsExtractor g, String s, float x, float y, float size, int color, Weight w) {
        if (s.isEmpty() || (color >>> 24) == 0) return;
        if (!available()) { fallback(g, s, x, y, size, color); return; }
        Sheet sh;
        try { sh = sheet(size, w); } catch (Throwable t) { failed = true; fallback(g, s, x, y, size, color); return; }
        int gs = sh.scale;
        var pose = g.pose();
        pose.pushMatrix();
        pose.scale(1f / gs, 1f / gs);
        float cx = x * gs;
        int top = Math.round(y * gs);
        for (int i = 0; i < s.length(); i++) {
            Glyph gl = sh.glyph(s.charAt(i));
            if (gl.w > 0) {
                g.blit(RenderPipelines.GUI_TEXTURED, gl.page.id, Math.round(cx) - Sheet.PAD, top + gl.yOff,
                    gl.u, gl.v, gl.w, gl.h, gl.w, gl.h, Sheet.SIZE, Sheet.SIZE, color);
            }
            cx += gl.advance;
        }
        pose.popMatrix();
        sh.flush();
    }

    private static void fallback(GuiGraphicsExtractor g, String s, float x, float y, float size, int color) {
        var pose = g.pose();
        pose.pushMatrix();
        float k = size / 9f;
        pose.translate(x, y + (lineHeight(size) - 8 * k) / 2f);
        pose.scale(k, k);
        g.text(Minecraft.getInstance().font, s, 0, 0, color, false);
        pose.popMatrix();
    }

    private static Sheet sheet(float size, Weight w) {
        int gs = guiScale();
        int px = Math.max(6, Math.round(size * gs));
        String key = w + "@" + px + "/" + gs;
        Sheet s = SHEETS.get(key);
        if (s == null) { s = new Sheet(BASE.get(w).deriveFont((float) px), gs, px); SHEETS.put(key, s); }
        return s;
    }

    /** Drop all atlases (e.g. after a resource reload); they are rebuilt on demand. */
    public static void clear() {
        for (Sheet s : SHEETS.values()) s.close();
        SHEETS.clear();
    }

    // ------------------------------------------------------------------ atlas

    private static final class Glyph {
        Page page; int u, v, w, h, yOff; float advance;
    }

    private static final class Page {
        final Identifier id;
        final NativeImage img;
        final DynamicTexture tex;
        int penX = 1, penY = 1, rowH;
        boolean dirty;
        Page() {
            id = Identifier.fromNamespaceAndPath("genxclient", "dynamic/uifont_" + (sheetCounter++));
            img = new NativeImage(Sheet.SIZE, Sheet.SIZE, true);
            img.fillRect(0, 0, Sheet.SIZE, Sheet.SIZE, 0);
            tex = new DynamicTexture(id::toString, img);
            Minecraft.getInstance().getTextureManager().register(id, tex);
        }
    }

    private static final class Sheet {
        static final int SIZE = 512, PAD = 2;
        final Font font;
        final int scale, px;
        final FontRenderContext frc = new FontRenderContext(null, true, true);
        final int ascent, lineH;
        final List<Page> pages = new ArrayList<>();
        final Map<Character, Glyph> glyphs = new HashMap<>();

        Sheet(Font font, int scale, int px) {
            this.font = font; this.scale = scale; this.px = px;
            var lm = font.getLineMetrics("Hg", frc);
            ascent = (int) Math.ceil(lm.getAscent());
            lineH = (int) Math.ceil(lm.getAscent() + lm.getDescent());
            for (char c = 32; c < 127; c++) glyph(c);
        }

        Glyph glyph(char c) {
            Glyph g = glyphs.get(c);
            if (g != null) return g;
            g = new Glyph();
            char draw = font.canDisplay(c) ? c : '?';
            GlyphVector gv = font.createGlyphVector(frc, String.valueOf(draw));
            g.advance = (float) gv.getGlyphMetrics(0).getAdvance();
            int boxH = Math.round(UiFont.lineHeight(px / (float) scale) * scale);
            int w = (int) Math.ceil(g.advance) + 2 * PAD + 1, h = lineH + 2 * PAD;
            if (c != ' ') {
                Page p = pages.isEmpty() ? null : pages.get(pages.size() - 1);
                if (p == null || !fits(p, w, h)) { p = new Page(); pages.add(p); }
                if (p.penX + w >= SIZE) { p.penX = 1; p.penY += p.rowH + 1; p.rowH = 0; }
                g.page = p; g.u = p.penX; g.v = p.penY; g.w = w; g.h = h;
                g.yOff = (boxH - lineH) / 2 - PAD;
                rasterize(p, gv, g.u, g.v, w, h);
                p.penX += w + 1; p.rowH = Math.max(p.rowH, h);
            }
            glyphs.put(c, g);
            return g;
        }

        boolean fits(Page p, int w, int h) {
            int x = p.penX, y = p.penY;
            if (x + w >= SIZE) { x = 1; y += p.rowH + 1; }
            return y + h < SIZE;
        }

        void rasterize(Page p, GlyphVector gv, int u, int v, int w, int h) {
            BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = bi.createGraphics();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.setColor(java.awt.Color.WHITE);
            g2.drawGlyphVector(gv, PAD, PAD + ascent);
            g2.dispose();
            for (int yy = 0; yy < h; yy++) {
                for (int xx = 0; xx < w; xx++) {
                    int a = (bi.getRGB(xx, yy) >>> 24);
                    p.img.setPixel(u + xx, v + yy, (a << 24) | 0xFFFFFF);
                }
            }
            p.dirty = true;
        }

        void flush() {
            for (Page p : pages) if (p.dirty) { p.tex.upload(); p.dirty = false; }
        }

        void close() {
            for (Page p : pages) { try { Minecraft.getInstance().getTextureManager().release(p.id); } catch (Throwable ignored) {} }
        }
    }
}
