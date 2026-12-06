package com.genxworld.client.ui;

import com.genxworld.client.modules.WorldMods;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** The waypoint list: add, rename, recolour, hide, lock, share and delete waypoints. */
public class WaypointScreen extends Screen {
    private static final int[] COLOURS = {0xFF7BD64F, 0xFF55FFFF, 0xFF4F8DFF, 0xFFB57CFF, 0xFFFF77CC, 0xFFF06560, 0xFFFFAA33, 0xFFFFE34D, 0xFFFFFFFF};
    private final Screen parent;
    private final WorldMods.Waypoints mod;
    private final TextField name = new TextField("Name");
    private final TextField coords = new TextField("X Y Z  (empty = where you stand)");
    private WorldMods.Waypoint renaming;
    private final TextField rename = new TextField("");
    private float scroll;
    private int mx, my;
    private final List<Object[]> hits = new ArrayList<>();
    private float px, py, pw, ph;

    public WaypointScreen(Screen parent, WorldMods.Waypoints mod) {
        super(Component.literal("Waypoints"));
        this.parent = parent;
        this.mod = mod;
        name.maxLength = 32;
        coords.maxLength = 40;
        rename.maxLength = 32;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { focus(null); mod.save(); minecraft.gui.setScreen(parent); }
    @Override public void removed() { name.focus(false); coords.focus(false); rename.focus(false); super.removed(); }

    private void hit(float x, float y, float w, float h, Runnable r) { hits.add(new Object[]{x, y, w, h, r}); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        Anim.frame();
        mx = mouseX; my = mouseY;
        hits.clear();
        pw = Math.min(width - 24, 460); ph = Math.min(height - 24, 330);
        px = (width - pw) / 2f; py = (height - ph) / 2f;
        Ui.rect(g, 0, 0, width, height, 0x66000000);
        Ui.shadow(g, px, py, pw, ph, 10, 14, 160);
        Ui.hairline(g, px, py, pw, ph, 10, 0x1FFFFFFF, Theme.BG);

        Ui.bold(g, "Waypoints", px + 14, py + 12, Ui.BIG, Theme.FG);
        Ui.text(g, "Saved for " + WorldMods.Waypoints.worldKey().replaceFirst("^\\w+:", ""), px + 14, py + 30, Ui.SMALL, Theme.FG3);
        boolean hidden = mod.hiddenAll();
        chip(g, px + pw - 14 - 70, py + 14, 70, hidden ? "Show all" : "Hide all", () -> mod.setHiddenAll(!hidden));

        // add row
        float ay = py + 48;
        name.render(g, px + 14, ay, 110, 18, Ui.inside(mx, my, px + 14, ay, 110, 18));
        hit(px + 14, ay, 110, 18, () -> { focus(name); });
        coords.render(g, px + 130, ay, pw - 130 - 14 - 64, 18, Ui.inside(mx, my, px + 130, ay, pw - 208, 18));
        hit(px + 130, ay, pw - 130 - 14 - 64, 18, () -> focus(coords));
        float bx = px + pw - 14 - 58;
        boolean bh = Ui.inside(mx, my, bx, ay, 58, 18);
        Ui.round(g, bx, ay, 58, 18, 5, bh ? Theme.ACCENT_STRONG : Theme.ACCENT);
        Ui.centered(g, "Add", bx + 29, ay + (18 - Ui.lineH(Ui.BODY)) / 2, Ui.BODY, Theme.ACCENT_TEXT, true);
        hit(bx, ay, 58, 18, this::add);

        // list
        float top = ay + 26, lh = ph - (top - py) - 12;
        List<WorldMods.Waypoint> list = mod.list();
        float rowH = 24, content = list.size() * (rowH + 3);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, content - lh)));
        g.enableScissor((int) px, (int) top, (int) (px + pw), (int) (top + lh));
        if (list.isEmpty()) Ui.centered(g, "No waypoints yet. Press Add, or the add key in game.", px + pw / 2, top + 20, Ui.BODY, Theme.FG3, false);
        var player = minecraft.player;
        float y = top - scroll;
        for (WorldMods.Waypoint w : new ArrayList<>(list)) {
            if (y + rowH >= top && y <= top + lh) row(g, w, px + 14, y, pw - 28, rowH, player == null ? -1 : Math.sqrt(player.distanceToSqr(w.x + 0.5, w.y, w.z + 0.5)));
            y += rowH + 3;
        }
        g.disableScissor();
    }

    private void row(GuiGraphicsExtractor g, WorldMods.Waypoint w, float x, float y, float wd, float h, double dist) {
        boolean hov = Ui.inside(mx, my, x, y, wd, h);
        Ui.hairline(g, x, y, wd, h, 6, Theme.LINE, hov ? Theme.CARD : Theme.SURFACE);
        Ui.round(g, x + 6, y + 6, 12, 12, 3, w.color | 0xFF000000);
        hit(x + 6, y + 6, 12, 12, () -> { w.color = next(w.color); mod.save(); });
        if (renaming == w) {
            rename.render(g, x + 24, y + 3, 120, 18, true);
        } else {
            Ui.bold(g, Ui.ellipsize(w.name + (w.death ? "  (death)" : ""), Ui.BODY, 130, true), x + 24, y + (h - Ui.lineH(Ui.BODY)) / 2, Ui.BODY, w.visible ? Theme.FG : Theme.FG3);
            hit(x + 24, y + 3, 130, 18, () -> { renaming = w; rename.set(w.name); focus(rename); });
        }
        String info = w.x + ", " + w.y + ", " + w.z + "  " + w.dim.replace("the_", "").replace('_', ' ') + (dist >= 0 && w.dim.equals(WorldMods.Waypoints.dim()) ? "  " + (int) dist + "m" : "");
        Ui.text(g, Ui.ellipsize(info, Ui.SMALL, wd - 330, false), x + 160, y + (h - Ui.lineH(Ui.SMALL)) / 2, Ui.SMALL, Theme.FG2);
        float bx = x + wd - 6;
        bx = small(g, bx, y + 4, w.visible ? "Hide" : "Show", () -> { w.visible = !w.visible; mod.save(); });
        bx = small(g, bx, y + 4, w.locked ? "Unlock" : "Lock", () -> { w.locked = !w.locked; mod.save(); });
        bx = small(g, bx, y + 4, "Share", () -> share(w));
        small(g, bx, y + 4, "Delete", () -> { if (!w.locked) mod.remove(w); });
    }

    private float small(GuiGraphicsExtractor g, float right, float y, String label, Runnable r) {
        float w = Ui.width(label, Ui.SMALL) + 12, x = right - w;
        boolean h = Ui.inside(mx, my, x, y, w, 16);
        Ui.round(g, x, y, w, 16, 4, h ? Theme.HOVER : Theme.ELEV);
        Ui.text(g, label, x + 6, y + (16 - Ui.lineH(Ui.SMALL)) / 2, Ui.SMALL, label.equals("Delete") ? 0xFFFF8B86 : Theme.FG2);
        hit(x, y, w, 16, r);
        return x - 4;
    }

    private void chip(GuiGraphicsExtractor g, float x, float y, float w, String label, Runnable r) {
        boolean h = Ui.inside(mx, my, x, y, w, 18);
        Ui.hairline(g, x, y, w, 18, 5, Theme.LINE_STRONG, h ? Theme.HOVER : Theme.ELEV);
        Ui.centered(g, label, x + w / 2, y + (18 - Ui.lineH(Ui.SMALL)) / 2, Ui.SMALL, Theme.FG, false);
        hit(x, y, w, 18, r);
    }

    private static int next(int c) {
        for (int i = 0; i < COLOURS.length; i++) if ((COLOURS[i] & 0xFFFFFF) == (c & 0xFFFFFF)) return COLOURS[(i + 1) % COLOURS.length];
        return COLOURS[0];
    }

    private void focus(TextField f) {
        name.focus(f == name); coords.focus(f == coords); rename.focus(f == rename);
        if (f != rename) commitRename();
    }

    private void commitRename() {
        if (renaming != null && !rename.value.isBlank()) { renaming.name = rename.value.trim(); mod.save(); }
        renaming = null;
        rename.focus(false);
    }

    private void add() {
        String n = name.value.isBlank() ? null : name.value.trim();
        String c = coords.value.trim();
        if (c.isEmpty()) mod.addHere(n);
        else {
            String[] parts = c.replace(",", " ").trim().split("\\s+");
            try {
                int x = Integer.parseInt(parts[0]), y = parts.length > 2 ? Integer.parseInt(parts[1]) : 64, z = Integer.parseInt(parts[parts.length > 2 ? 2 : 1]);
                var l = mod.list();
                l.add(new WorldMods.Waypoint(n == null ? "Waypoint " + (l.size() + 1) : n, x, y, z, WorldMods.Waypoints.dim(), COLOURS[l.size() % COLOURS.length]));
                mod.save();
            } catch (Exception ignored) { return; }
        }
        name.set(""); coords.set("");
    }

    private void share(WorldMods.Waypoint w) {
        if (minecraft.getConnection() == null) return;
        minecraft.getConnection().sendChat("[Waypoint] " + w.name + ": " + w.x + ", " + w.y + ", " + w.z + " (" + w.dim.replace("the_", "") + ")");
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Object[] h = hits.get(i);
            if (Ui.inside(e.x(), e.y(), (float) h[0], (float) h[1], (float) h[2], (float) h[3])) { ((Runnable) h[4]).run(); return true; }
        }
        focus(null);
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double sx, double sy) { scroll -= (float) sy * 24; return true; }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (rename.focused) {
            if (e.input() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN) { commitRename(); return true; }
            if (e.isEscape()) { renaming = null; rename.focus(false); return true; }
            return rename.keyPressed(e);
        }
        if ((name.focused || coords.focused) && e.input() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN) { add(); return true; }
        if (name.keyPressed(e) || coords.keyPressed(e)) return true;
        if (e.isEscape()) { onClose(); return true; }
        return super.keyPressed(e);
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        return rename.charTyped(e) || name.charTyped(e) || coords.charTyped(e) || super.charTyped(e);
    }
}
