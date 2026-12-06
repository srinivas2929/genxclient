package com.genxworld.client.module;

import com.genxworld.client.ui.HudDraw;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A mod drawn on the in-game HUD. Its position is stored as a fraction of the screen
 * (plus which corner it is anchored to) so layouts survive window and GUI-scale changes.
 * Drag it around in Edit HUD.
 */
public abstract class HudModule extends Module {
    public double x, y;
    private final double defX, defY;
    public final Setting.Num scale;
    public final Setting.Bool background;
    public final Setting.Color backgroundColor;
    public final Setting.Color textColor;
    public final Setting.Bool textShadow;
    /** Last drawn size in GUI pixels (after scaling), used by Edit HUD. */
    public int drawnW, drawnH;
    /** False until the user moves the element; until then it is stacked automatically in its corner. */
    public boolean placed;

    protected HudModule(String id, String name, Category cat, String icon, String desc, boolean defaultOn, double x, double y) {
        super(id, name, cat, icon, desc, defaultOn);
        this.x = this.defX = x; this.y = this.defY = y;
        header("Look");
        scale = add(new Setting.Num("Size", 1.0, 0.5, 3.0, 0.05, 2, "x").help("Makes this element bigger or smaller."));
        background = add(new Setting.Bool("Background", true).help("Draws a dark box behind it so it is easy to read."));
        backgroundColor = add(new Setting.Color("Background colour", 0x80000000).<Setting.Color>showIf(background::on).help("Colour and see-through amount of the box."));
        textColor = add(new Setting.Color("Text colour", 0xFFFFFFFF, false).help("Colour of the text."));
        textShadow = add(new Setting.Bool("Text shadow", true).help("Adds a small shadow under the text."));
        header("Options");
    }

    /** Hides the generic text settings for elements that draw no text. */
    protected void noTextSettings() { settings.remove(textColor); settings.remove(textShadow); }

    public void resetPosition() { x = defX; y = defY; placed = false; }

    public double defaultX() { return defX; }
    public double defaultY() { return defY; }

    /**
     * Draw at the local origin and return {width, height} in unscaled GUI pixels, or null to
     * draw nothing. {@code preview} is true in Edit HUD, where sample data should be shown.
     */
    protected abstract int[] draw(GuiGraphicsExtractor g, HudDraw d, boolean preview);

    public final void render(GuiGraphicsExtractor g, int screenW, int screenH, boolean preview) {
        float s = scale.f();
        int px = screenX(screenW), py = screenY(screenH);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(px, py);
        pose.scale(s, s);
        int[] size;
        try { size = draw(g, new HudDraw(g, this), preview); }
        finally { pose.popMatrix(); }
        if (size == null) { drawnW = drawnH = 0; return; }
        drawnW = Math.round(size[0] * s);
        drawnH = Math.round(size[1] * s);
    }

    /** Position is a fraction of the free space, so x = 1 keeps the element flush with the right edge whatever its width. */
    public int screenX(int screenW) { return (int) Math.round(Math.max(0, Math.min(1, x)) * Math.max(0, screenW - drawnW)); }
    public int screenY(int screenH) { return (int) Math.round(Math.max(0, Math.min(1, y)) * Math.max(0, screenH - drawnH)); }

    /** Moves the element so its top-left is at the given GUI pixel position. */
    public void moveTo(int px, int py, int screenW, int screenH) {
        int fw = Math.max(1, screenW - drawnW), fh = Math.max(1, screenH - drawnH);
        x = Math.max(0, Math.min(1, px / (double) fw));
        y = Math.max(0, Math.min(1, py / (double) fh));
    }

    /** Places the element at an exact pixel position without marking it as moved by the user. */
    public void autoPlace(int px, int py, int screenW, int screenH) {
        int fw = Math.max(1, screenW - drawnW), fh = Math.max(1, screenH - drawnH);
        x = Math.max(0, Math.min(1, px / (double) fw));
        y = Math.max(0, Math.min(1, py / (double) fh));
    }
}
