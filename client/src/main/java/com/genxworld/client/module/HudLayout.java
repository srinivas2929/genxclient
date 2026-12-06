package com.genxworld.client.module;

import java.util.ArrayList;
import java.util.List;

/**
 * Default layout: elements the user has not moved yet are stacked in their corner so they
 * never overlap, whatever the screen size. Bottom-centre elements stack above the hotbar.
 */
public final class HudLayout {
    private static final int MARGIN = 2, GAP = 2, HOTBAR_CLEARANCE = 62;

    private HudLayout() {}

    // reused every frame (render thread only) so arranging the HUD allocates nothing
    private static final List<HudModule> tl = new ArrayList<>(), tr = new ArrayList<>(), bl = new ArrayList<>(),
        br = new ArrayList<>(), tc = new ArrayList<>(), bc = new ArrayList<>();

    public static void arrange(int w, int h) {
        tl.clear(); tr.clear(); bl.clear(); br.clear(); tc.clear(); bc.clear();
        for (HudModule m : Modules.hud()) {
            if (!m.isEnabled() || m.placed) continue;
            double dx = m.defaultX(), dy = m.defaultY();
            boolean center = Math.abs(dx - 0.5) < 0.01, top = dy < 0.5;
            if (center) (top ? tc : bc).add(m);
            else if (dx < 0.5) (top ? tl : bl).add(m);
            else (top ? tr : br).add(m);
        }
        stackDown(tl, w, h, false);
        stackDown(tr, w, h, true);
        stackUp(bl, w, h, false, MARGIN);
        stackUp(br, w, h, true, MARGIN);
        int y = MARGIN;
        for (HudModule m : tc) { m.autoPlace((w - m.drawnW) / 2, y, w, h); y += m.drawnH + GAP; }
        y = h - HOTBAR_CLEARANCE;
        for (HudModule m : bc) { y -= m.drawnH; m.autoPlace((w - m.drawnW) / 2, y, w, h); y -= GAP; }
    }

    private static void stackDown(List<HudModule> list, int w, int h, boolean right) {
        list.sort((a, b) -> Double.compare(a.defaultY(), b.defaultY()));
        int y = MARGIN;
        for (HudModule m : list) {
            m.autoPlace(right ? w - m.drawnW - MARGIN : MARGIN, y, w, h);
            if (m.drawnH > 0) y += m.drawnH + GAP;
        }
    }

    private static void stackUp(List<HudModule> list, int w, int h, boolean right, int bottom) {
        list.sort((a, b) -> Double.compare(b.defaultY(), a.defaultY()));
        int y = h - bottom;
        for (HudModule m : list) {
            y -= m.drawnH;
            m.autoPlace(right ? w - m.drawnW - MARGIN : MARGIN, y, w, h);
            if (m.drawnH > 0) y -= GAP;
        }
    }
}
