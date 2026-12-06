package com.genxworld.client.ui;

import com.genxworld.client.modules.Waypoint;
import com.genxworld.client.modules.Waypoints;
import com.genxworld.client.util.Input;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Waypoint manager: a list grouped by folder on the left, an editor on the right.
 * Add waypoints where you stand or at the block you look at, sort them into folders, move them
 * between dimensions, navigate to them, share or delete them.
 */
public class WaypointScreen extends Screen implements Nav.GenXScreen {
    private final Screen parent;
    private final Waypoints mod;
    private final TextField search = new TextField("Search");
    private final TextField nameField = new TextField("Name");
    private final TextField xField = new TextField("X"), yField = new TextField("Y"), zField = new TextField("Z");
    private final TextField folderField = new TextField("Folder name");
    private final List<TextField> fields = List.of(search, nameField, xField, yField, zField, folderField);

    private Waypoint selected;
    private String selectedFolder;
    private final Set<String> collapsed = new HashSet<>();
    private int sort;                       // 0 distance, 1 name, 2 newest
    private float scroll, contentH;
    private int mx, my;
    private final List<Object[]> hits = new ArrayList<>();
    private float px, py, pw, ph;

    public WaypointScreen(Screen parent, Waypoints mod) {
        super(Component.literal("Waypoints"));
        this.parent = parent;
        this.mod = mod;
        for (TextField f : List.of(xField, yField, zField)) { f.maxLength = 9; f.filter = s -> s.matches("-?\\d*"); }
        nameField.maxLength = 32;
        folderField.maxLength = 24;
        search.maxLength = 32;
        nameField.onChange = s -> { if (selected != null && !s.isBlank()) { selected.name = s.trim(); mod.save(); } };
        xField.onChange = s -> setCoord(0, s);
        yField.onChange = s -> setCoord(1, s);
        zField.onChange = s -> setCoord(2, s);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public Screen parentScreen() { return parent; }
    @Override public void onClose() { focus(null); mod.save(); minecraft.gui.setScreen(parent); }
    @Override public void removed() { for (TextField f : fields) f.focus(false); super.removed(); }

    private void setCoord(int axis, String s) {
        if (selected == null || s.isEmpty() || s.equals("-")) return;
        try {
            int v = Integer.parseInt(s);
            if (axis == 0) selected.x = v; else if (axis == 1) selected.y = v; else selected.z = v;
            mod.save();
        } catch (NumberFormatException ignored) {}
    }

    private void select(Waypoint w) {
        selected = w;
        selectedFolder = null;
        focus(null);
        if (w != null) {
            nameField.set(w.name);
            xField.set(String.valueOf(w.x)); yField.set(String.valueOf(w.y)); zField.set(String.valueOf(w.z));
        }
    }

    private void selectFolder(String f) {
        selected = null;
        selectedFolder = f;
        focus(null);
        folderField.set(f);
    }

    private void hit(float x, float y, float w, float h, Runnable r) { hits.add(new Object[]{x, y, w, h, r}); }
    private boolean over(float x, float y, float w, float h) { return Ui.inside(mx, my, x, y, w, h); }

    // ================================================================== drawing

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        mx = mouseX; my = mouseY;
        hits.clear();
        pw = Math.min(width - 16, 600); ph = Math.min(height - 16, 360);
        px = (width - pw) / 2f; py = (height - ph) / 2f;
        Ui.rect(g, px, py, pw, ph, Theme.BG);
        ModMenuScreen.frame(g, px, py, pw, ph, Theme.LINE_STRONG);

        Ui.text(g, "Waypoints", px + 10, py + 8, 9, Theme.FG);
        Ui.text(g, Ui.ellipsize(Waypoints.worldKey().replaceFirst("^\\w+:", "") + "  -  " + Waypoint.dimLabel(Waypoints.dim()), 9, pw / 2f, false),
            px + 10 + Ui.width("Waypoints", 9) + 8, py + 8, 9, Theme.FG3);
        float rx = px + pw - 10;
        rx = button(g, rx, py + 6, "Close", false, this::onClose);
        button(g, rx, py + 6, mod.hiddenAll() ? "Show all" : "Hide all", mod.hiddenAll(), () -> mod.setHiddenAll(!mod.hiddenAll()));

        float ty = py + 26;
        float sx = px + 10, sw = Math.min(140, pw * 0.28f);
        search.render(g, sx, ty, sw, 16, over(sx, ty, sw, 16));
        hit(sx, ty, sw, 16, () -> focus(search));
        float bx = sx + sw + 6;
        bx = leftButton(g, bx, ty, "+ Here", () -> select(mod.addHere(null)));
        bx = leftButton(g, bx, ty, "+ Block", () -> {
            Waypoint w = mod.addLookedBlock(null);
            if (w != null) select(w);
        });
        bx = leftButton(g, bx, ty, "+ Folder", () -> {
            String n = "Folder " + (mod.data().folders.size() + 1);
            mod.addFolder(n);
            selectFolder(n);
            focus(folderField);
        });
        String sortLabel = switch (sort) { case 1 -> "Sort: Name"; case 2 -> "Sort: Newest"; default -> "Sort: Distance"; };
        leftButton(g, bx, ty, sortLabel, () -> sort = (sort + 1) % 3);

        float listX = px + 10, listY = ty + 22, listW = (pw - 30) * 0.52f, listH = ph - (listY - py) - 10;
        float edX = listX + listW + 10, edW = pw - 30 - listW;
        drawList(g, listX, listY, listW, listH);
        Ui.rect(g, edX, listY, edW, listH, Theme.SURFACE);
        ModMenuScreen.frame(g, edX, listY, edW, listH, Theme.LINE);
        if (selected != null && mod.list().contains(selected)) drawEditor(g, edX + 8, listY + 8, edW - 16);
        else if (selectedFolder != null && mod.data().folders.contains(selectedFolder)) drawFolderEditor(g, edX + 8, listY + 8, edW - 16);
        else {
            selected = null;
            float hy = listY + 10;
            for (String l : Ui.wrap("Pick a waypoint or folder on the left to edit it. \"+ Here\" saves where you stand, \"+ Block\" marks the block you look at.", 9, edW - 16)) {
                Ui.text(g, l, edX + 8, hy, 9, Theme.FG3); hy += 10;
            }
        }
    }

    private List<Waypoint> sorted(List<Waypoint> in) {
        List<Waypoint> out = new ArrayList<>(in);
        var p = minecraft.player;
        switch (sort) {
            case 1 -> out.sort(Comparator.comparing(w -> w.name.toLowerCase(Locale.ROOT)));
            case 2 -> out.sort(Comparator.comparingLong((Waypoint w) -> w.created).reversed());
            default -> {
                if (p != null) out.sort(Comparator.comparingDouble(w -> {
                    var pos = mod.shownPos(w);
                    return pos == null ? Double.MAX_VALUE : p.distanceToSqr(pos);
                }));
            }
        }
        return out;
    }

    private void drawList(GuiGraphicsExtractor g, float x, float y, float w, float h) {
        Ui.rect(g, x, y, w, h, Theme.SURFACE);
        ModMenuScreen.frame(g, x, y, w, h, Theme.LINE);
        String q = search.value.trim().toLowerCase(Locale.ROOT);
        List<Waypoint> all = new ArrayList<>();
        for (Waypoint wp : mod.list()) if (q.isEmpty() || wp.name.toLowerCase(Locale.ROOT).contains(q)) all.add(wp);
        List<String> folders = new ArrayList<>(mod.data().folders);
        for (Waypoint wp : all) if (!wp.folder().isEmpty() && !folders.contains(wp.folder())) folders.add(wp.folder());

        g.enableScissor((int) x + 1, (int) y + 1, (int) (x + w - 1), (int) (y + h - 1));
        float cy = y + 3 - scroll;
        for (String f : folders) {
            List<Waypoint> in = new ArrayList<>();
            for (Waypoint wp : all) if (f.equals(wp.folder())) in.add(wp);
            if (!q.isEmpty() && in.isEmpty()) continue;
            cy = folderRow(g, f, in.size(), x + 3, cy, w - 6, y, h);
            if (!collapsed.contains(f)) for (Waypoint wp : sorted(in)) cy = row(g, wp, x + 3, cy, w - 6, y, h, true);
        }
        List<Waypoint> loose = new ArrayList<>();
        for (Waypoint wp : all) if (wp.folder().isEmpty()) loose.add(wp);
        if (!folders.isEmpty() && !loose.isEmpty()) { Ui.text(g, "No folder", x + 6, cy + 3, 9, Theme.FG3); cy += 14; }
        for (Waypoint wp : sorted(loose)) cy = row(g, wp, x + 3, cy, w - 6, y, h, false);
        if (all.isEmpty() && folders.isEmpty()) Ui.text(g, q.isEmpty() ? "No waypoints yet." : "Nothing found.", x + 6, cy + 4, 9, Theme.FG3);
        g.disableScissor();
        contentH = cy + scroll - y;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentH - h + 3)));
    }

    private static boolean visibleIn(float cy, float rowH, float top, float h) { return cy + rowH > top && cy < top + h; }

    private float folderRow(GuiGraphicsExtractor g, String f, int count, float x, float cy, float w, float top, float h) {
        float rh = 16;
        if (visibleIn(cy, rh, top, h)) {
            boolean sel = f.equals(selectedFolder), hv = over(x, cy, w, rh) && my >= top && my < top + h;
            Ui.rect(g, x, cy, w, rh, sel ? Theme.ACCENT_SOFT : hv ? Theme.HOVER : Theme.ELEV);
            boolean open = !collapsed.contains(f);
            Ui.text(g, open ? "v" : ">", x + 4, cy + 3, 9, Theme.FG2);
            boolean hiddenF = mod.folderHidden(f);
            Ui.text(g, Ui.ellipsize(f, 9, w - 80, false) + "  (" + count + ")", x + 14, cy + 3, 9, hiddenF ? Theme.FG3 : Theme.FG);
            float ex = x + w - 34;
            Ui.text(g, hiddenF ? "Show" : "Hide", ex + 4, cy + 3, 9, over(ex, cy, 32, rh) ? Theme.FG : Theme.FG3);
            hit(x, cy, 12, rh, () -> { if (!collapsed.remove(f)) collapsed.add(f); });
            hit(x + 12, cy, w - 46, rh, () -> selectFolder(f));
            hit(ex, cy, 32, rh, () -> mod.toggleFolder(f));
        }
        return cy + rh + 2;
    }

    private float row(GuiGraphicsExtractor g, Waypoint wp, float x, float cy, float w, float top, float h, boolean indent) {
        float rh = 18;
        if (visibleIn(cy, rh, top, h)) {
            float ix = indent ? x + 8 : x, iw = w - (ix - x);
            boolean sel = wp == selected, hv = over(ix, cy, iw, rh) && my >= top && my < top + h;
            Ui.rect(g, ix, cy, iw, rh, sel ? Theme.ACCENT_SOFT : hv ? Theme.CARD_HOVER : Theme.CARD);
            Ui.rect(g, ix + 4, cy + 5, 8, 8, wp.color | 0xFF000000);
            boolean vis = wp.visible && !mod.folderHidden(wp.folder());
            String tag = wp.block ? " [block]" : wp.death ? " [death]" : "";
            String info = Waypoint.dimLabel(wp.dim);
            var pos = mod.shownPos(wp);
            if (pos != null && minecraft.player != null) info = Waypoints.fmtDist(Math.sqrt(minecraft.player.distanceToSqr(pos)));
            if (wp == mod.target()) info = "> " + info;
            float infoW = Ui.width(info, 9);
            Ui.text(g, Ui.ellipsize(wp.name + tag, 9, iw - infoW - 26, false), ix + 16, cy + 4, 9, vis ? Theme.FG : Theme.FG3);
            Ui.text(g, info, ix + iw - 4 - infoW, cy + 4, 9, wp == mod.target() ? 0xFFFFE34D : Theme.FG3);
            hit(ix, cy, iw, rh, () -> select(wp));
        }
        return cy + rh + 2;
    }

    private void drawEditor(GuiGraphicsExtractor g, float x, float y, float w) {
        Waypoint wp = selected;
        float cy = y;
        label(g, "Name", x, cy); cy += 11;
        nameField.render(g, x, cy, w, 16, over(x, cy, w, 16)); hit(x, cy, w, 16, () -> focus(nameField)); cy += 21;

        label(g, "Position  X / Y / Z", x, cy); cy += 11;
        float fw = (w - 8 - 44) / 3f;
        xField.render(g, x, cy, fw, 16, over(x, cy, fw, 16)); hit(x, cy, fw, 16, () -> focus(xField));
        yField.render(g, x + fw + 4, cy, fw, 16, over(x + fw + 4, cy, fw, 16)); hit(x + fw + 4, cy, fw, 16, () -> focus(yField));
        zField.render(g, x + 2 * (fw + 4), cy, fw, 16, over(x + 2 * (fw + 4), cy, fw, 16)); hit(x + 2 * (fw + 4), cy, fw, 16, () -> focus(zField));
        smallBtn(g, x + w - 40, cy, 40, "Here", () -> {
            if (minecraft.player == null) return;
            wp.x = minecraft.player.getBlockX(); wp.y = minecraft.player.getBlockY(); wp.z = minecraft.player.getBlockZ();
            wp.dim = Waypoints.dim(); mod.save(); select(wp);
        });
        cy += 21;

        label(g, "Dimension", x, cy); cy += 11;
        float dx = x;
        for (String d : new String[]{"overworld", "the_nether", "the_end"}) {
            String l = Waypoint.dimLabel(d);
            float bw = Ui.width(l, 9) + 10;
            chipBox(g, dx, cy, bw, l, d.equals(wp.dim), () -> { wp.dim = d; mod.save(); });
            dx += bw + 3;
        }
        float aw = Ui.width("All", 9) + 10;
        if (dx + 3 + aw <= x + w) chipBox(g, dx + 3, cy, aw, "All", wp.allDims, () -> { wp.allDims = !wp.allDims; mod.save(); });
        cy += 20;

        label(g, "Folder (click to change)", x, cy); cy += 11;
        List<String> folders = new ArrayList<>(mod.data().folders);
        folders.add(0, "");
        int idx = Math.max(0, folders.indexOf(wp.folder()));
        String fl = wp.folder().isEmpty() ? "No folder" : wp.folder();
        chipBox(g, x, cy, w, "< " + Ui.ellipsize(fl, 9, w - 30, false) + " >", false, () -> { wp.folder = folders.get((idx + 1) % folders.size()); mod.save(); });
        cy += 20;

        label(g, "Colour", x, cy); cy += 11;
        float cw = Math.min(14, (w - (Waypoints.COLOURS.length - 1) * 2) / Waypoints.COLOURS.length);
        for (int i = 0; i < Waypoints.COLOURS.length; i++) {
            int c = Waypoints.COLOURS[i];
            float cx = x + i * (cw + 2);
            if ((c & 0xFFFFFF) == (wp.color & 0xFFFFFF)) Ui.rect(g, cx - 1, cy - 1, cw + 2, cw + 2, 0xFFFFFFFF);
            Ui.rect(g, cx, cy, cw, cw, c);
            hit(cx, cy, cw, cw, () -> { wp.color = c; mod.save(); });
        }
        cy += cw + 6;

        float half = (w - 4) / 2;
        toggleBox(g, x, cy, half, "Visible", wp.visible, () -> { wp.visible = !wp.visible; mod.save(); });
        toggleBox(g, x + half + 4, cy, half, "Light beam", wp.beam, () -> { wp.beam = !wp.beam; mod.save(); });
        cy += 18;
        toggleBox(g, x, cy, half, "Block outline", wp.block, () -> { wp.block = !wp.block; mod.save(); });
        toggleBox(g, x + half + 4, cy, half, "Delete on arrival", wp.temporary, () -> { wp.temporary = !wp.temporary; mod.save(); });
        cy += 18;
        toggleBox(g, x, cy, half, "Locked", wp.locked, () -> { wp.locked = !wp.locked; mod.save(); });
        cy += 22;

        float bw = (w - 9) / 4;
        boolean nav = mod.target() == wp;
        smallBtn(g, x, cy, bw, nav ? "Stop" : "Navigate", () -> mod.setTarget(nav ? null : wp));
        smallBtn(g, x + bw + 3, cy, bw, "Share", () -> share(wp));
        smallBtn(g, x + 2 * (bw + 3), cy, bw, "Teleport", () -> {
            if (minecraft.getConnection() != null) minecraft.getConnection().sendCommand("tp @s " + wp.x + " " + wp.y + " " + wp.z);
        });
        smallBtn(g, x + 3 * (bw + 3), cy, bw, wp.locked ? "Locked" : "Delete", () -> { if (!wp.locked) { mod.remove(wp); select(null); } });
    }

    private void drawFolderEditor(GuiGraphicsExtractor g, float x, float y, float w) {
        String f = selectedFolder;
        float cy = y;
        label(g, "Folder name (Enter to save)", x, cy); cy += 11;
        folderField.render(g, x, cy, w, 16, over(x, cy, w, 16)); hit(x, cy, w, 16, () -> focus(folderField)); cy += 22;
        int n = 0;
        for (Waypoint wp : mod.list()) if (f.equals(wp.folder())) n++;
        Ui.text(g, n + (n == 1 ? " waypoint" : " waypoints") + " in this folder.", x, cy, 9, Theme.FG2); cy += 16;
        float half = (w - 4) / 2;
        boolean hiddenF = mod.folderHidden(f);
        smallBtn(g, x, cy, half, hiddenF ? "Show folder" : "Hide folder", () -> mod.toggleFolder(f));
        smallBtn(g, x + half + 4, cy, half, "Delete folder", () -> { mod.deleteFolder(f); selectedFolder = null; });
        cy += 22;
        for (String l : Ui.wrap("Deleting a folder keeps its waypoints; they just move out of it. To put a waypoint into a folder, pick the waypoint and click Folder.", 9, w)) {
            Ui.text(g, l, x, cy, 9, Theme.FG3); cy += 10;
        }
    }

    // ================================================================== widgets

    private void label(GuiGraphicsExtractor g, String s, float x, float y) { Ui.text(g, s, x, y, 9, Theme.FG3); }

    private float button(GuiGraphicsExtractor g, float right, float y, String label, boolean active, Runnable r) {
        float w = Ui.width(label, 9) + 12, x = right - w;
        boolean h = over(x, y, w, 15);
        Ui.rect(g, x, y, w, 15, active ? Theme.ACCENT : h ? Theme.HOVER : Theme.CARD);
        ModMenuScreen.frame(g, x, y, w, 15, Theme.LINE_STRONG);
        Ui.text(g, label, x + 6, y + 3, 9, active ? Theme.ACCENT_TEXT : Theme.FG);
        hit(x, y, w, 15, r);
        return x - 4;
    }

    private float leftButton(GuiGraphicsExtractor g, float x, float y, String label, Runnable r) {
        float w = Ui.width(label, 9) + 12;
        if (x + w > px + pw - 10) return x;
        boolean h = over(x, y, w, 16);
        Ui.rect(g, x, y, w, 16, h ? Theme.HOVER : Theme.CARD);
        ModMenuScreen.frame(g, x, y, w, 16, Theme.LINE_STRONG);
        Ui.text(g, label, x + 6, y + 3, 9, Theme.FG);
        hit(x, y, w, 16, r);
        return x + w + 4;
    }

    private void smallBtn(GuiGraphicsExtractor g, float x, float y, float w, String label, Runnable r) {
        boolean h = over(x, y, w, 16);
        boolean danger = label.startsWith("Delete");
        Ui.rect(g, x, y, w, 16, h ? (danger ? 0xFF5A2020 : Theme.HOVER) : Theme.ELEV);
        ModMenuScreen.frame(g, x, y, w, 16, Theme.LINE_STRONG);
        Ui.centered(g, Ui.ellipsize(label, 9, w - 4, false), x + w / 2, y + 3, 9, danger ? 0xFFFF8B86 : Theme.FG, false);
        hit(x, y, w, 16, r);
    }

    private void chipBox(GuiGraphicsExtractor g, float x, float y, float w, String label, boolean on, Runnable r) {
        boolean h = over(x, y, w, 16);
        Ui.rect(g, x, y, w, 16, on ? Theme.ACCENT : h ? Theme.HOVER : Theme.ELEV);
        Ui.centered(g, label, x + w / 2, y + 3, 9, on ? Theme.ACCENT_TEXT : Theme.FG2, false);
        hit(x, y, w, 16, r);
    }

    private void toggleBox(GuiGraphicsExtractor g, float x, float y, float w, String label, boolean on, Runnable r) {
        boolean h = over(x, y, w, 15);
        Ui.rect(g, x, y, w, 15, h ? Theme.HOVER : Theme.ELEV);
        Ui.rect(g, x + 3, y + 3, 9, 9, on ? Theme.ACCENT : Theme.OFF);
        if (on) Ui.rect(g, x + 5, y + 5, 5, 5, Theme.ACCENT_TEXT);
        Ui.text(g, Ui.ellipsize(label, 9, w - 18, false), x + 15, y + 3, 9, on ? Theme.FG : Theme.FG2);
        hit(x, y, w, 15, r);
    }

    private void focus(TextField f) { for (TextField t : fields) t.focus(t == f); }

    private void share(Waypoint w) {
        if (minecraft.getConnection() == null) return;
        minecraft.getConnection().sendChat("[Waypoint] " + w.name + ": " + w.x + ", " + w.y + ", " + w.z + " (" + Waypoint.dimLabel(w.dim) + ")");
    }

    // ================================================================== input

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        if (e.button() != Input.LEFT) return true;
        boolean wasFolder = folderField.focused;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Object[] h = hits.get(i);
            if (Ui.inside(e.x(), e.y(), (float) h[0], (float) h[1], (float) h[2], (float) h[3])) {
                if (wasFolder) commitFolder();
                ((Runnable) h[4]).run();
                return true;
            }
        }
        if (wasFolder) commitFolder();
        focus(null);
        return true;
    }

    private void commitFolder() {
        if (selectedFolder == null) return;
        String to = folderField.value.trim();
        if (!to.isEmpty() && !to.equals(selectedFolder)) {
            mod.renameFolder(selectedFolder, to);
            if (mod.data().folders.contains(to)) selectedFolder = to;
        }
    }

    @Override public boolean mouseScrolled(double x, double y, double sx, double sy) { scroll = Math.max(0, scroll - (float) sy * 20); return true; }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (folderField.focused && e.input() == InputConstants.KEY_RETURN) { commitFolder(); focus(null); return true; }
        for (TextField f : fields) if (f.keyPressed(e)) return true;
        if (e.isEscape()) { onClose(); return true; }
        if (selected != null && e.input() == InputConstants.KEY_DELETE && !selected.locked) { mod.remove(selected); select(null); return true; }
        return super.keyPressed(e);
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        for (TextField f : fields) if (f.charTyped(e)) return true;
        return super.charTyped(e);
    }
}
