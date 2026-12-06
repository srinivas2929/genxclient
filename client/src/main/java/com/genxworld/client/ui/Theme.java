package com.genxworld.client.ui;

/** Colours of the GenX mod menu (ARGB). Same palette as the GenXClient launcher. */
public final class Theme {
    private Theme() {}
    public static final int SCRIM = 0x8C050706;
    public static final int BG = 0xF20B0D0C;
    public static final int BG2 = 0xFF101312;
    public static final int SURFACE = 0xFF141816;
    public static final int CARD = 0xFF181D1A;
    public static final int ELEV = 0xFF1F2521;
    public static final int HOVER = 0xFF252C27;
    public static final int FG = 0xFFEEF2EF;
    public static final int FG2 = 0xFFA1ABA4;
    public static final int FG3 = 0xFF6C7570;
    public static final int ACCENT = 0xFF7BD64F;
    public static final int ACCENT_STRONG = 0xFF63C039;
    public static final int ACCENT_SOFT = 0x1F7BD64F;
    public static final int ACCENT_TEXT = 0xFF0B1408;
    public static final int LINE = 0x13FFFFFF;
    public static final int LINE_STRONG = 0x24FFFFFF;
    public static final int WARN = 0xFFF3B74A;
    public static final int DANGER = 0xFFF06560;
    public static final int OFF = 0xFF2A312C;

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
