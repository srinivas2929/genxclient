package com.genxworld.client.ui;

import com.genxworld.client.module.Setting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;

/** Pop-up colour picker: saturation/brightness square, hue bar, see-through bar, hex box, rainbow switch and presets. */
final class ColorPicker {
    private static final int[] PRESETS = {0xFFFFFFFF, 0xFF7BD64F, 0xFF55FFFF, 0xFF4F8DFF, 0xFFB57CFF, 0xFFFF77CC, 0xFFFF5555, 0xFFFFAA33, 0xFFFFE34D, 0xFF000000};
    private final Setting.Color setting;
    private final float x, y, w = 172, h;
    private float hue, sat, val, alpha;
    private int dragging;   // 0 none, 1 square, 2 hue, 3 alpha
    private final TextField hex = new TextField("RRGGBB");

    ColorPicker(Setting.Color setting, float x, float below, float bottomLimit) {
        this.setting = setting;
        this.h = setting.alpha ? 150 : 136;
        this.x = x;
        this.y = below + h > bottomLimit - 4 ? below - h - 22 : below;
        int c = setting.raw();
        float[] hsb = java.awt.Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null);
        hue = hsb[0]; sat = hsb[1]; val = hsb[2]; alpha = (c >>> 24) / 255f;
        hex.maxLength = 8;
        hex.set(String.format("%06X", c & 0xFFFFFF));
        hex.filter = s -> s.matches("[0-9a-fA-F]*");
        hex.onChange = s -> {
            if (s.length() == 6 || s.length() == 8) {
                int v = (int) Long.parseLong(s, 16);
                int a = s.length() == 8 ? v >>> 24 : Math.round(alpha * 255);
                int rgb = s.length() == 8 ? v & 0xFFFFFF : v;
                float[] h2 = java.awt.Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
                hue = h2[0]; sat = h2[1]; val = h2[2]; alpha = a / 255f;
                apply(false);
            }
        };
    }

    boolean typing() { return hex.focused; }

    void close() { hex.focus(false); }

    private float sqX() { return x + 8; }
    private float sqY() { return y + 8; }
    private static final float SQ_W = 136, SQ_H = 76;

    void render(GuiGraphicsExtractor g, int mx, int my) {
        Ui.shadow(g, x, y, w, h, 8, 10, 170);
        Ui.hairline(g, x, y, w, h, 8, Theme.LINE_STRONG, Theme.ELEV);
        float sx = sqX(), sy = sqY();
        // saturation/brightness square: columns go white -> hue, each column fades to black
        int hueRgb = java.awt.Color.HSBtoRGB(hue, 1, 1) | 0xFF000000;
        int cols = 34;
        float cw = SQ_W / cols;
        for (int i = 0; i < cols; i++) {
            int top = Theme.mix(0xFFFFFFFF, hueRgb, i / (float) (cols - 1));
            Ui.vGradient(g, sx + i * cw, sy, cw + 0.4f, SQ_H, top, 0xFF000000);
        }
        float kx = sx + sat * SQ_W, ky = sy + (1 - val) * SQ_H;
        Ui.circleFill(g, kx, ky, 3.5f, 0xFFFFFFFF);
        Ui.circleFill(g, kx, ky, 2.5f, current() | 0xFF000000);

        // hue bar
        float hx = sx + SQ_W + 6, hw = 14;
        int steps = 24;
        for (int i = 0; i < steps; i++) {
            int a = java.awt.Color.HSBtoRGB(i / (float) steps, 1, 1) | 0xFF000000;
            int b = java.awt.Color.HSBtoRGB((i + 1) / (float) steps, 1, 1) | 0xFF000000;
            Ui.vGradient(g, hx, sy + i * SQ_H / steps, hw, SQ_H / steps + 0.4f, a, b);
        }
        Ui.rect(g, hx - 1, sy + hue * SQ_H - 1, hw + 2, 2, 0xFFFFFFFF);

        float ry = sy + SQ_H + 7;
        if (setting.alpha) {
            ModMenuScreen.checker(g, sx, ry, SQ_W + 6 + hw, 8);
            int opaque = current() | 0xFF000000;
            Ui.hGradient(g, sx, ry, SQ_W + 6 + hw, 8, opaque & 0x00FFFFFF, opaque);
            Ui.rect(g, sx + alpha * (SQ_W + 6 + hw) - 1, ry - 1, 2, 10, 0xFFFFFFFF);
            ry += 14;
        }

        // hex + preview + rainbow
        Ui.text(g, "#", sx, ry + (16 - Ui.lineH(Ui.SMALL)) / 2, Ui.SMALL, Theme.FG3);
        hex.render(g, sx + 8, ry, 62, 16, Ui.inside(mx, my, sx + 8, ry, 62, 16));
        ModMenuScreen.checker(g, sx + 76, ry, 24, 16);
        Ui.round(g, sx + 76, ry, 24, 16, 4, setting.argb());
        boolean rb = setting.chroma();
        float rx = sx + 106, rw = SQ_W + 6 + hw - 106;
        Ui.hairline(g, rx, ry, rw, 16, 5, rb ? Theme.ACCENT : Theme.LINE_STRONG, rb ? Theme.ACCENT_SOFT : Theme.BG2);
        Ui.centered(g, "Rainbow", rx + rw / 2, ry + (16 - Ui.lineH(Ui.SMALL)) / 2, Ui.SMALL, rb ? Theme.ACCENT : Theme.FG2, false);

        // presets
        float py = ry + 21, pw = (SQ_W + 6 + hw - (PRESETS.length - 1) * 3) / PRESETS.length;
        for (int i = 0; i < PRESETS.length; i++) {
            float bx = sx + i * (pw + 3);
            Ui.round(g, bx, py, pw, 10, 3, 0x30FFFFFF);
            Ui.round(g, bx + 0.5f, py + 0.5f, pw - 1, 9, 2.5f, PRESETS[i]);
        }
    }

    private int current() {
        int rgb = java.awt.Color.HSBtoRGB(hue, sat, val) & 0xFFFFFF;
        int a = setting.alpha ? Math.round(alpha * 255) : 255;
        return (a << 24) | rgb;
    }

    private void apply(boolean updateHex) {
        setting.set(current());
        if (updateHex) hex.set(String.format("%06X", current() & 0xFFFFFF));
    }

    boolean mouseClicked(double mx, double my) {
        if (!Ui.inside(mx, my, x, y, w, h)) return false;
        float sx = sqX(), sy = sqY(), hw = 14, hx = sx + SQ_W + 6;
        hex.focus(false);
        if (Ui.inside(mx, my, sx - 2, sy - 2, SQ_W + 4, SQ_H + 4)) { dragging = 1; mouseDragged(mx, my); return true; }
        if (Ui.inside(mx, my, hx - 2, sy - 2, hw + 4, SQ_H + 4)) { dragging = 2; mouseDragged(mx, my); return true; }
        float ry = sy + SQ_H + 7;
        if (setting.alpha) {
            if (Ui.inside(mx, my, sx - 2, ry - 2, SQ_W + 6 + hw + 4, 12)) { dragging = 3; mouseDragged(mx, my); return true; }
            ry += 14;
        }
        if (Ui.inside(mx, my, sx + 8, ry, 62, 16)) { hex.focus(true); return true; }
        float rx = sx + 106, rw = SQ_W + 6 + hw - 106;
        if (Ui.inside(mx, my, rx, ry, rw, 16)) { setting.setChroma(!setting.chroma()); return true; }
        float py = ry + 21, pw = (SQ_W + 6 + hw - (PRESETS.length - 1) * 3) / PRESETS.length;
        for (int i = 0; i < PRESETS.length; i++) {
            if (Ui.inside(mx, my, sx + i * (pw + 3), py, pw, 10)) {
                int c = PRESETS[i];
                float[] hsb = java.awt.Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null);
                hue = hsb[0]; sat = hsb[1]; val = hsb[2];
                setting.setChroma(false);
                apply(true);
                return true;
            }
        }
        return true;
    }

    void mouseDragged(double mx, double my) {
        float sx = sqX(), sy = sqY();
        switch (dragging) {
            case 1 -> { sat = clamp((float) (mx - sx) / SQ_W); val = 1 - clamp((float) (my - sy) / SQ_H); apply(true); }
            case 2 -> { hue = clamp((float) (my - sy) / SQ_H); apply(true); }
            case 3 -> { alpha = clamp((float) (mx - sx) / (SQ_W + 20)); apply(true); }
            default -> {}
        }
    }

    void mouseReleased() { dragging = 0; }

    boolean keyPressed(KeyEvent e) { return hex.keyPressed(e); }
    boolean charTyped(CharacterEvent e) { return hex.charTyped(e); }

    private static float clamp(float v) { return Math.max(0, Math.min(1, v)); }
}
