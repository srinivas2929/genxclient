package com.genxworld.client.ui;

/** Colours of the mod menu (ARGB): plain dark greys with one accent, no GenX branding. */
public final class Theme {
    private Theme() {}
    public static final int SCRIM = 0x80000000;
    public static final int BG = 0xF0121212;
    public static final int BG2 = 0xFF0E0E0E;
    public static final int SURFACE = 0xFF181818;
    public static final int CARD = 0xFF1B1B1B;
    public static final int CARD_HOVER = 0xFF232323;
    public static final int ELEV = 0xFF262626;
    public static final int HOVER = 0xFF303030;
    public static final int FG = 0xFFE8E8E8;
    public static final int FG2 = 0xFFB4B4B4;
    public static final int FG3 = 0xFF7C7C7C;
    public static final int ACCENT = 0xFFD9822B;
    public static final int ACCENT_STRONG = 0xFFE89540;
    public static final int ACCENT_SOFT = 0x33D9822B;
    public static final int ACCENT_TEXT = 0xFFFFFFFF;
    public static final int ACCENT_LINE = 0xFF8C5A28;
    public static final int LINE = 0xFF262626;
    public static final int LINE_STRONG = 0xFF333333;
    public static final int WARN = 0xFFF3B74A;
    public static final int DANGER = 0xFFE05A50;
    public static final int OFF = 0xFF3A3A3A;

    public static int alpha(int argb, float a) {
        int al = Math.round(((argb >>> 24) & 255) * Math.max(0, Math.min(1, a)));
        return (al << 24) | (argb & 0xFFFFFF);
    }

    public static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int aa = a >>> 24, ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
        int ba = b >>> 24, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return Math.round(aa + (ba - aa) * t) << 24 | Math.round(ar + (br - ar) * t) << 16 | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
    }
}
