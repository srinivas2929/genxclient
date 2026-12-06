package com.genxworld.client.ui;

import com.genxworld.client.GenXClient;
import com.genxworld.client.config.ConfigStore;
import com.genxworld.client.module.HudModule;
import com.genxworld.client.module.Modules;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Edit HUD: drag elements to move them, scroll over one to resize it, right-click to open
 * its options. Elements snap to the screen edges, the centre lines and each other.
 */
public class HudEditorScreen extends Screen implements Nav.GenXScreen {
    private static final int SNAP = 4;
    private final Screen parent;
    private HudModule selected, dragging;
    private int grabX, grabY;
    private boolean snapX, snapY;
    private int guideX = -1, guideY = -1;
    private int mx, my;

    public HudEditorScreen(Screen parent) {
        super(Component.literal("Edit HUD"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public Screen parentScreen() { return parent; }
    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float d) {}
    @Override public void onClose() { ConfigStore.save(); minecraft.gui.setScreen(parent); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        Anim.frame();
        mx = mouseX; my = mouseY;
        g.fill(0, 0, width, height, 0x40000000);
        // faint centre lines
        g.fill(width / 2, 0, width / 2 + 1, height, 0x14FFFFFF);
        g.fill(0, height / 2, width, height / 2 + 1, 0x14FFFFFF);

        HudModule hover = null;
        com.genxworld.client.module.HudLayout.arrange(width, height);
        for (HudModule m : Modules.hud()) {
            if (!m.isEnabled()) continue;
            try { m.render(g, width, height, true); } catch (Throwable t) { continue; }
            int x = m.screenX(width), y = m.screenY(height), w = Math.max(8, m.drawnW), h = Math.max(8, m.drawnH);
            boolean over = mx >= x && my >= y && mx < x + w && my < y + h;
            if (over) hover = m;
            int c = m == selected || m == dragging ? Theme.ACCENT : over ? 0xB0FFFFFF : 0x50FFFFFF;
            outline(g, x - 1, y - 1, w + 2, h + 2, c);
        }
        if (guideX >= 0) g.fill(guideX, 0, guideX + 1, height, 0xAAD9822B);
        if (guideY >= 0) g.fill(0, guideY, width, guideY + 1, 0xAAD9822B);

        HudModule label = dragging != null ? dragging : hover != null ? hover : selected;
        if (label != null) {
            int x = label.screenX(width), y = label.screenY(height);
            String name = label.name + "  " + Math.round(label.scale.v() * 100) + "%";
            float w = Ui.width(name, Ui.SMALL) + 10;
            float ly = y - 14 < 2 ? y + label.drawnH + 3 : y - 14;
            float lx = Math.max(2, Math.min(width - w - 2, x));
            Ui.round(g, lx, ly, w, 12, 3, 0xE0101312);
            Ui.text(g, name, lx + 5, ly + (12 - Ui.lineH(Ui.SMALL)) / 2, Ui.SMALL, Theme.FG);
        }

        // toolbar
        float bw = 254, bx = (width - bw) / 2f, by = 8;
        Ui.shadow(g, bx, by, bw, 26, 7, 6, 120);
        Ui.hairline(g, bx, by, bw, 26, 7, Theme.LINE_STRONG, 0xF0101312);
        tool(g, bx + 4, by + 4, 70, "Done", true);
        tool(g, bx + 78, by + 4, 82, "All mods", false);
        tool(g, bx + 164, by + 4, 86, "Reset layout", false);
        String tip = "Drag to move  -  Scroll to resize  -  Right-click for options";
        float tw = Ui.width(tip, Ui.SMALL) + 12;
        Ui.round(g, (width - tw) / 2f, height - 18, tw, 12, 3, 0xC0101312);
        Ui.centered(g, tip, width / 2f, height - 18 + (12 - Ui.lineH(Ui.SMALL)) / 2, Ui.SMALL, Theme.FG2, false);
    }

    private void tool(GuiGraphicsExtractor g, float x, float y, float w, String label, boolean primary) {
        boolean h = Ui.inside(mx, my, x, y, w, 18);
        if (primary) Ui.round(g, x, y, w, 18, 5, h ? Theme.ACCENT_STRONG : Theme.ACCENT);
        else Ui.round(g, x, y, w, 18, 5, h ? Theme.HOVER : Theme.ELEV);
        Ui.centered(g, label, x + w / 2, y + (18 - Ui.lineH(Ui.BODY)) / 2, Ui.BODY, primary ? Theme.ACCENT_TEXT : Theme.FG, true);
    }

    private static void outline(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y, x + 1, y + h, c);
        g.fill(x + w - 1, y, x + w, y + h, c);
    }

    private HudModule at(double x, double y) {
        HudModule found = null;
        for (HudModule m : Modules.hud()) {
            if (!m.isEnabled()) continue;
            int sx = m.screenX(width), sy = m.screenY(height), w = Math.max(8, m.drawnW), h = Math.max(8, m.drawnH);
            if (x >= sx && y >= sy && x < sx + w && y < sy + h) found = m;
        }
        return found;
    }

    /** CI self-test: left-click and drag a HUD element; it must move and the editor must stay open. */
    java.util.List<String> selfTest() {
        java.util.List<String> bad = new java.util.ArrayList<>();
        HudModule m = null;
        for (HudModule o : Modules.hud()) if (o.isEnabled() && o.drawnW > 0) { m = o; break; }
        if (m == null) { bad.add("no visible HUD element to test"); return bad; }
        var left = new net.minecraft.client.input.MouseButtonInfo(com.genxworld.client.util.Input.LEFT, 0);
        int sx = m.screenX(width) + 2, sy = m.screenY(height) + 2;
        int tx = width / 2, ty = height / 2;
        mouseClicked(new MouseButtonEvent(sx, sy, left), false);
        if (minecraft.gui.screen() != this) bad.add("left click on '" + m.name + "' left the HUD editor");
        mouseDragged(new MouseButtonEvent(tx, ty, left), tx - sx, ty - sy);
        mouseReleased(new MouseButtonEvent(tx, ty, left));
        int nx = m.screenX(width);
        if (Math.abs(nx - (tx - 2)) > 12) bad.add("dragging '" + m.name + "' did not move it (x=" + nx + ", wanted ~" + (tx - 2) + ")");
        m.resetPosition();
        return bad;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        double x = e.x(), y = e.y();
        float bw = 254, bx = (width - bw) / 2f, by = 8;
        if (Ui.inside(x, y, bx, by, bw, 26)) {
            if (Ui.inside(x, y, bx + 4, by + 4, 70, 18)) onClose();
            else if (Ui.inside(x, y, bx + 78, by + 4, 82, 18)) { ConfigStore.save(); minecraft.gui.setScreen(new ModMenuScreen(Nav.root(this))); }
            else if (Ui.inside(x, y, bx + 164, by + 4, 86, 18)) { for (HudModule m : Modules.hud()) m.resetPosition(); GenXClient.markDirty(); }
            return true;
        }
        HudModule m = at(x, y);
        if (m == null) { selected = null; return true; }
        if (e.button() == com.genxworld.client.util.Input.RIGHT) {
            ConfigStore.save();
            minecraft.gui.setScreen(new ModMenuScreen(this).openSettingsDirect(m));
            return true;
        }
        selected = dragging = m;
        grabX = (int) x - m.screenX(width);
        grabY = (int) y - m.screenY(height);
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (dragging == null) return false;
        int w = dragging.drawnW, h = dragging.drawnH;
        int nx = (int) e.x() - grabX, ny = (int) e.y() - grabY;
        guideX = guideY = -1;
        if (!e.hasShiftDown()) {
            int[] sx = snap(nx, w, width, true), sy = snap(ny, h, height, false);
            nx = sx[0]; guideX = sx[1];
            ny = sy[0]; guideY = sy[1];
        }
        nx = Math.max(0, Math.min(width - w, nx));
        ny = Math.max(0, Math.min(height - h, ny));
        dragging.moveTo(nx, ny, width, height);
        dragging.placed = true;
        GenXClient.markDirty();
        return true;
    }

    /** Returns {snapped position, guide line or -1}. */
    private int[] snap(int pos, int size, int screen, boolean horizontal) {
        int best = pos, guide = -1, bestD = SNAP + 1;
        int[][] candidates = {
            {2, -1}, {screen - size - 2, -1}, {screen / 2 - size / 2, screen / 2}
        };
        for (int[] c : candidates) {
            int d = Math.abs(pos - c[0]);
            if (d < bestD) { bestD = d; best = c[0]; guide = c[1]; }
        }
        for (HudModule o : Modules.hud()) {
            if (o == dragging || !o.isEnabled() || o.drawnW == 0) continue;
            int os = horizontal ? o.screenX(width) : o.screenY(height);
            int osz = horizontal ? o.drawnW : o.drawnH;
            int[][] edges = {{os, os}, {os + osz - size, os + osz}, {os + osz + 2, os + osz + 1}, {os - size - 2, os - 1}};
            for (int[] c : edges) {
                int d = Math.abs(pos - c[0]);
                if (d < bestD) { bestD = d; best = c[0]; guide = c[1]; }
            }
        }
        return bestD <= SNAP ? new int[]{best, guide} : new int[]{pos, -1};
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        dragging = null;
        guideX = guideY = -1;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sx, double sy) {
        HudModule m = at(x, y);
        if (m == null) m = selected;
        if (m == null) return false;
        m.scale.set(m.scale.v() + (sy > 0 ? 0.05 : -0.05));
        selected = m;
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (e.isEscape()) { onClose(); return true; }
        if (selected != null) {
            int dx = e.isLeft() ? -1 : e.isRight() ? 1 : 0, dy = e.isUp() ? -1 : e.isDown() ? 1 : 0;
            if (dx != 0 || dy != 0) {
                selected.moveTo(selected.screenX(width) + dx, selected.screenY(height) + dy, width, height);
                selected.placed = true;
                GenXClient.markDirty();
                return true;
            }
        }
        return super.keyPressed(e);
    }
}
