package com.genxworld.client.module;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A module drawn on the in-game HUD. Position is stored as a fraction of the
 * screen so layouts survive resolution and GUI-scale changes; drag it in Edit HUD.
 */
public abstract class HudModule extends Module {
    public double x, y;
    private final double defX, defY;
    public final Setting.Int scale = add(new Setting.Int("Scale", 100, 50, 250, 5, "%"));
    public final Setting.Bool background = add(new Setting.Bool("Background", true));
    public final Setting.Color color = add(new Setting.Color("Text colour", 0));
    /** Last drawn size in screen pixels (after scaling), used by the HUD editor. */
    public int drawnW, drawnH;

    protected HudModule(String id, String name, String glyph, String desc, boolean defaultOn, double x, double y) {
        super(id, name, Category.HUD, glyph, desc, defaultOn);
        this.x = this.defX = x; this.y = this.defY = y;
    }

    protected HudModule(String id, String name, Category cat, String glyph, String desc, boolean defaultOn, double x, double y) {
        super(id, name, cat, glyph, desc, defaultOn);
        this.x = this.defX = x; this.y = this.defY = y;
    }

    public void resetPosition() { x = defX; y = defY; }

    /** Draw at the local origin and return {width, height} in unscaled pixels, or null to draw nothing. */
    protected abstract int[] draw(GuiGraphicsExtractor g, Font font, boolean preview);

    public final void render(GuiGraphicsExtractor g, Font font, int screenW, int screenH, boolean preview) {
        float s = scale.v() / 100f;
        int px = (int) Math.round(x * screenW), py = (int) Math.round(y * screenH);
        // keep fully on screen
        px = Math.max(0, Math.min(px, screenW - drawnW));
        py = Math.max(0, Math.min(py, screenH - drawnH));
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(px, py);
        pose.scale(s, s);
        int[] size = draw(g, font, preview);
        pose.popMatrix();
        if (size == null) { drawnW = drawnH = 0; return; }
        drawnW = Math.round(size[0] * s);
        drawnH = Math.round(size[1] * s);
    }

    /** Screen-space top-left (clamped exactly like render()). */
    public int screenX(int screenW) { return Math.max(0, Math.min((int) Math.round(x * screenW), screenW - drawnW)); }
    public int screenY(int screenH) { return Math.max(0, Math.min((int) Math.round(y * screenH), screenH - drawnH)); }

    /** Standard GenX text box. */
    protected int[] textBox(GuiGraphicsExtractor g, Font font, String text) {
        int w = font.width(text) + 10, h = font.lineHeight + 7;
        if (background.on()) {
            g.fill(0, 0, w, h, 0x8C000000);
            g.fill(0, 0, 2, h, 0xFF8BE33A);   // GenX accent bar
        }
        g.text(font, text, 6, 4, color.argb(), true);
        return new int[]{w, h};
    }
}
