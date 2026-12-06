package com.genxworld.client.ui;

import com.genxworld.client.GenXClient;
import com.genxworld.client.config.ConfigStore;
import com.genxworld.client.module.Category;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Modules;
import com.genxworld.client.module.Setting;
import com.genxworld.client.util.Input;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The GenX mod menu (Right Shift by default). Sidebar with categories, a grid of mod cards,
 * and a settings page for every mod. Drawn immediate-mode: every frame records clickable
 * areas ({@link Hit}) which mouse events then use.
 */
public class ModMenuScreen extends Screen {
    private static final float SIDEBAR = 128, PAD = 12;

    private final Screen parent;
    private Category category;          // null = all mods
    private boolean enabledOnly;
    private Module open;                // settings page of this mod, or null for the grid
    private final TextField search = new TextField("Search mods");
    private final TextField editText = new TextField("");
    private Setting.Text editingText;
    private final TextField staticField = new TextField("");

    private float scroll, scrollTarget, contentH, viewH;
    private float pageAnim = 1f;
    private final Map<Object, Float> hoverAnim = new HashMap<>();

    private final List<Hit> hits = new ArrayList<>();
    private Drag drag;
    private Setting.Key capturing;
    private ColorPicker picker;
    private Dropdown dropdown;
    private int mouseX, mouseY;
    private float clipX0, clipY0, clipX1, clipY1;
    private boolean clipped;

    public ModMenuScreen(Screen parent) {
        super(Component.literal("GenX Client"));
        this.parent = parent;
        search.onChange = s -> { scrollTarget = 0; };
        search.maxLength = 40;
        editText.onChange = s -> { if (editingText != null) editingText.set(s); };
    }

    public ModMenuScreen openSettings(Module m) { this.open = m; return this; }

    /** True while the user is typing or binding a key (the menu key must not close the menu). */
    public boolean isTyping() { return search.focused || editText.focused || capturing != null || (picker != null && picker.typing()); }

    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public void onClose() { ConfigStore.save(); minecraft.gui.setScreen(parent); }

    // ================================================================== layout

    private float px, py, pw, ph;
    private float sideItemH = 18;

    private void layout() {
        pw = Math.min(width - 24, 620);
        ph = Math.min(height - 24, 372);
        px = (width - pw) / 2f;
        py = (height - ph) / 2f;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        Anim.frame();
        mouseX = mx; mouseY = my;
        hits.clear();
        layout();
        pageAnim = Ui.approach(pageAnim, 1f, 14f);
        scroll = Ui.approach(scroll, scrollTarget, 18f);

        Ui.rect(g, 0, 0, width, height, 0x66000000);
        Ui.shadow(g, px, py, pw, ph, 10, 14, 160);
        Ui.hairline(g, px, py, pw, ph, 10, 0x1FFFFFFF, Theme.BG);

        drawSidebar(g);
        float cx = px + SIDEBAR + 1, cw = pw - SIDEBAR - 1;
        if (open != null) drawSettingsPage(g, cx, py, cw, ph, open);
        else drawGrid(g, cx, py, cw, ph);

        if (dropdown != null || picker != null) g.nextStratum();
        if (dropdown != null) dropdown.render(g);
        if (picker != null) picker.render(g, mx, my);
    }

    // ================================================================== sidebar

    private void drawSidebar(GuiGraphicsExtractor g) {
        float x = px, y = py, w = SIDEBAR;
        Ui.round(g, x, y, w, ph, 10, Theme.BG2);
        Ui.rect(g, x + w - 10, y, 10, ph, Theme.BG2);
        Ui.rect(g, x + w, y, 1f / Ui.scale(), ph, Theme.LINE);

        // brand
        Ui.round(g, x + PAD, y + 14, 18, 18, 5, Theme.ACCENT);
        Ui.centered(g, "G", x + PAD + 9, y + 14 + (18 - Ui.lineH(10)) / 2, 10, Theme.ACCENT_TEXT, true);
        Ui.bold(g, "GenX Client", x + PAD + 24, y + 13, 9.5f, Theme.FG);
        Ui.text(g, Modules.visible().size() + " built-in mods", x + PAD + 24, y + 24, Ui.SMALL, Theme.FG3);

        // categories: shrink the rows if the window is short so they never run under the buttons
        float listTop = y + 44, listBottom = py + ph - PAD - 18 - 22 - 6;
        int n = 1;
        for (Category c : Category.values()) for (Module m : Modules.visible()) if (m.category == c) { n++; break; }
        boolean compact = (listBottom - listTop) < 11 + n * 20;
        float iy = listTop;
        if (!compact) { Ui.text(g, "MODS", x + PAD, iy + 2, 6.5f, Theme.FG3); iy += 13; }
        sideItemH = Math.max(12, Math.min(18, (listBottom - iy) / n - 2));
        iy = sideItem(g, x, iy, w, "All mods", null, Modules.visible().size());
        for (Category c : Category.values()) {
            int cnt = 0;
            for (Module m : Modules.visible()) if (m.category == c) cnt++;
            if (cnt > 0) iy = sideItem(g, x, iy, w, c.label, c, cnt);
        }

        // bottom buttons
        float by = py + ph - PAD - 18;
        button(g, x + PAD, by, w - 2 * PAD, 18, "Client settings", false, () -> { open = Modules.clientSettings(); resetScroll(); });
        by -= 22;
        button(g, x + PAD, by, w - 2 * PAD, 18, "Edit HUD", true, () -> minecraft.gui.setScreen(new HudEditorScreen(this)));
    }

    private float sideItem(GuiGraphicsExtractor g, float x, float y, float w, String label, Category c, int count) {
        boolean active = open == null && category == c;
        float ix = x + 6, iw = w - 12, ih = sideItemH;
        boolean hover = hovered(ix, y, iw, ih);
        float h = anim("side" + label, hover || active ? 1 : 0);
        if (active) Ui.round(g, ix, y, iw, ih, 5, Theme.ACCENT_SOFT);
        else if (h > 0.01f) Ui.round(g, ix, y, iw, ih, 5, Theme.alpha(Theme.ELEV, h));
        if (active) Ui.round(g, ix, y + 4, 2.5f, ih - 8, 1.25f, Theme.ACCENT);
        Ui.text(g, label, ix + 9, y + (ih - Ui.lineH(Ui.BODY)) / 2, Ui.BODY, active ? Theme.FG : Theme.mix(Theme.FG2, Theme.FG, h));
        String n = String.valueOf(count);
        Ui.text(g, n, ix + iw - 7 - Ui.width(n, Ui.SMALL), y + (ih - Ui.lineH(Ui.SMALL)) / 2, Ui.SMALL, active ? Theme.ACCENT : Theme.FG3);
        hit(ix, y, iw, ih, b -> { category = c; open = null; resetScroll(); });
        return y + ih + 2;
    }

    // ================================================================== grid of mods

    private List<Module> filtered() {
        String q = search.value.trim().toLowerCase(Locale.ROOT);
        List<Module> out = new ArrayList<>();
        for (Module m : Modules.visible()) {
            if (category != null && m.category != category) continue;
            if (enabledOnly && !m.isEnabled()) continue;
            if (!q.isEmpty() && !(m.name.toLowerCase(Locale.ROOT).contains(q) || m.description.toLowerCase(Locale.ROOT).contains(q))) continue;
            out.add(m);
        }
        return out;
    }

    private void drawGrid(GuiGraphicsExtractor g, float x, float y, float w, float h) {
        float hx = x + PAD + 4;
        String title = category == null ? "All mods" : category.label;
        String sub = category == null ? "Click a card to turn a mod on or off. Use Options to change how it works." : category.blurb;
        Ui.bold(g, title, hx, y + 12, Ui.BIG, Theme.FG);
        float subW = Math.max(80, w - 2 * PAD - Math.min(150, w * 0.32f) - Ui.width("On only", Ui.SMALL) - 30);
        List<String> subLines = Ui.wrap(sub, Ui.SMALL, subW);
        for (int i = 0; i < Math.min(2, subLines.size()); i++) Ui.text(g, subLines.get(i), hx, y + 30 + i * Ui.lineH(Ui.SMALL), Ui.SMALL, Theme.FG3);

        float sw = Math.min(150, w * 0.32f), sx = x + w - PAD - 4 - sw, sy = y + 14;
        search.render(g, sx, sy, sw, 18, hovered(sx, sy, sw, 18));
        hit(sx, sy, sw, 18, b -> { blurFields(); search.focus(true); });
        // "On only" chip
        float cw = Ui.width("On only", Ui.SMALL) + 14, cx = sx - cw - 6;
        boolean ch = hovered(cx, sy, cw, 18);
        Ui.hairline(g, cx, sy, cw, 18, 9, enabledOnly ? Theme.ACCENT : ch ? 0x38FFFFFF : Theme.LINE_STRONG, enabledOnly ? 0xFF1A2A14 : Theme.BG2);
        Ui.text(g, "On only", cx + 7, sy + (18 - Ui.lineH(Ui.SMALL)) / 2, Ui.SMALL, enabledOnly ? Theme.ACCENT : Theme.FG2);
        hit(cx, sy, cw, 18, b -> { enabledOnly = !enabledOnly; resetScroll(); });

        float top = y + 34 + Math.min(2, subLines.size()) * Ui.lineH(Ui.SMALL) + 4, left = x + PAD, areaW = w - 2 * PAD, areaH = h - (top - y) - PAD;
        viewH = areaH;
        List<Module> mods = filtered();
        float gap = 7, minW = 148;
        int cols = Math.max(1, (int) ((areaW + gap) / (minW + gap)));
        float cardW = (areaW - gap * (cols - 1)) / cols, cardH = 62;
        int rows = (mods.size() + cols - 1) / cols;
        contentH = rows * (cardH + gap) - gap;
        clampScroll();
        clip(g, left - 2, top - 2, areaW + 4, areaH + 4);
        float a = Anim.easeOut(pageAnim);
        for (int i = 0; i < mods.size(); i++) {
            int r = i / cols, c = i % cols;
            float cx2 = left + c * (cardW + gap), cy2 = top + r * (cardH + gap) - scroll + (1 - a) * 8;
            if (cy2 + cardH < top - 4 || cy2 > top + areaH + 4) continue;
            card(g, mods.get(i), cx2, cy2, cardW, cardH);
        }
        if (mods.isEmpty()) Ui.centered(g, "No mods match your search.", left + areaW / 2, top + 30, Ui.BODY, Theme.FG3, false);
        unclip(g);
        scrollbar(g, left + areaW + 3, top, areaH);
    }

    private void card(GuiGraphicsExtractor g, Module m, float x, float y, float w, float h) {
        boolean on = m.isEnabled();
        boolean hover = hovered(x, y, w, h);
        float ha = anim("card" + m.id, hover ? 1 : 0);
        float oa = anim("on" + m.id, on ? 1 : 0);
        int bg = Theme.mix(Theme.CARD, Theme.HOVER, ha);
        Ui.hairline(g, x, y, w, h, 7, Theme.mix(Theme.LINE, 0x337BD64F, oa), bg);

        // icon tile
        float is = 22;
        Ui.round(g, x + 9, y + 9, is, is, 6, Theme.mix(Theme.ELEV, 0x2E7BD64F, oa));
        Ui.centered(g, m.icon, x + 9 + is / 2, y + 9 + (is - Ui.lineH(8)) / 2, 8, Theme.mix(Theme.FG2, Theme.ACCENT, oa), true);

        float tx = x + 9 + is + 7, tw = w - (tx - x) - 9;
        Ui.bold(g, Ui.ellipsize(m.name, Ui.BODY, tw, true), tx, y + 9, Ui.BODY, Theme.FG);
        Ui.text(g, on ? "On" : "Off", tx, y + 20, Ui.SMALL, on ? Theme.ACCENT : Theme.FG3);

        List<String> lines = Ui.wrap(m.description, 6.5f, w - 18);
        for (int i = 0; i < Math.min(1, lines.size()); i++) {
            String ln = lines.size() > 1 ? Ui.ellipsize(lines.get(0) + " " + lines.get(1), 6.5f, w - 18, false) : lines.get(0);
            Ui.text(g, ln, x + 9, y + 35, 6.5f, Theme.FG3);
        }

        // footer: options + switch
        float fy = y + h - 17;
        if (m.hasSettings()) {
            float ow = Ui.width("Options", Ui.SMALL) + 12;
            boolean oh = hovered(x + 6, fy, ow, 13);
            if (oh) Ui.round(g, x + 6, fy, ow, 13, 4, Theme.ELEV);
            Ui.text(g, "Options", x + 12, fy + (13 - Ui.lineH(Ui.SMALL)) / 2, Ui.SMALL, oh ? Theme.FG : Theme.FG2);
        }
        toggle(g, x + w - 9 - 24, fy + 0.5f, 24, 12, oa);

        hit(x, y, w, h, b -> {
            if (b == 1 && m.hasSettings()) { open = m; resetScroll(); return; }
            m.toggle();
        });
        if (m.hasSettings()) hit(x + 6, fy, Ui.width("Options", Ui.SMALL) + 12, 13, b -> { open = m; resetScroll(); });
    }

    // ================================================================== settings page

    private void drawSettingsPage(GuiGraphicsExtractor g, float x, float y, float w, float h, Module m) {
        float hx = x + PAD + 4;
        // back
        float bw = Ui.width("Back", Ui.SMALL) + 18;
        boolean bh = hovered(hx - 4, y + 10, bw, 14);
        if (bh) Ui.round(g, hx - 4, y + 10, bw, 14, 4, Theme.ELEV);
        chevronLeft(g, hx + 1, y + 13.5f, bh ? Theme.FG : Theme.FG2);
        Ui.text(g, "Back", hx + 9, y + 10 + (14 - Ui.lineH(Ui.SMALL)) / 2, Ui.SMALL, bh ? Theme.FG : Theme.FG2);
        hit(hx - 4, y + 10, bw, 14, b -> { open = null; capturing = null; picker = null; dropdown = null; blurFields(); resetScroll(); });

        boolean client = m == Modules.clientSettings();
        Ui.bold(g, m.name, hx, y + 28, Ui.BIG, Theme.FG);
        List<String> desc = Ui.wrap(m.description, Ui.SMALL, w - 2 * PAD - 120);
        float dy = y + 45;
        for (String l : desc) { Ui.text(g, l, hx, dy, Ui.SMALL, Theme.FG3); dy += Ui.lineH(Ui.SMALL); }

        float rx = x + w - PAD - 4;
        if (!client) {
            float oa = anim("on" + m.id, m.isEnabled() ? 1 : 0);
            toggle(g, rx - 30, y + 31, 30, 15, oa);
            hit(rx - 30, y + 31, 30, 15, b -> m.toggle());
            Ui.text(g, m.isEnabled() ? "On" : "Off", rx - 36 - Ui.width(m.isEnabled() ? "On" : "Off", Ui.BODY), y + 31 + (15 - Ui.lineH(Ui.BODY)) / 2, Ui.BODY, m.isEnabled() ? Theme.ACCENT : Theme.FG2);
        }
        float resetW = Ui.width("Reset to default", Ui.SMALL) + 14;
        ghostButton(g, rx - resetW, y + 10, resetW, 14, "Reset to default", () -> { m.resetSettings(); GenXClient.markDirty(); });

        float top = Math.max(dy + 6, y + 62), left = x + PAD, areaW = w - 2 * PAD, areaH = h - (top - y) - PAD;
        viewH = areaH;
        clip(g, left - 2, top - 2, areaW + 4, areaH + 4);
        float cy = top - scroll + (1 - Anim.easeOut(pageAnim)) * 8;
        for (Setting<?> s : m.settings) {
            if (!s.visible()) continue;
            if (s instanceof Setting.Header hd) {
                if (nextVisibleIsHeaderOrEnd(m, s)) continue;
                cy += 6;
                Ui.text(g, hd.name.toUpperCase(Locale.ROOT), left + 2, cy, 6.5f, Theme.FG3);
                cy += 12;
                continue;
            }
            cy = settingRow(g, s, left, cy, areaW) + 4;
        }
        contentH = cy + scroll - top;
        clampScroll();
        unclip(g);
        scrollbar(g, left + areaW + 3, top, areaH);
    }

    private boolean nextVisibleIsHeaderOrEnd(Module m, Setting<?> header) {
        int i = m.settings.indexOf(header);
        for (int j = i + 1; j < m.settings.size(); j++) {
            Setting<?> s = m.settings.get(j);
            if (!s.visible()) continue;
            return s instanceof Setting.Header;
        }
        return true;
    }

    private float settingRow(GuiGraphicsExtractor g, Setting<?> s, float x, float y, float w) {
        float ctrlW = controlWidth(s);
        float textW = w - ctrlW - 30;
        List<String> help = s.help.isEmpty() ? List.of() : Ui.wrap(s.help, 6.5f, textW);
        float rowH = Math.max(24, 9 + Ui.lineH(Ui.BODY) + help.size() * Ui.lineH(6.5f) + 2);
        boolean hover = hovered(x, y, w, rowH);
        float ha = anim(s, hover ? 1 : 0);
        Ui.hairline(g, x, y, w, rowH, 6, Theme.LINE, Theme.mix(Theme.SURFACE, Theme.CARD, ha));
        Ui.text(g, s.name, x + 9, y + 5, Ui.BODY, Theme.FG);
        float hy = y + 5 + Ui.lineH(Ui.BODY);
        for (String l : help) { Ui.text(g, l, x + 9, hy, 6.5f, Theme.FG3); hy += Ui.lineH(6.5f); }
        float cx = x + w - 9 - ctrlW, cy = y + rowH / 2;
        control(g, s, cx, cy, ctrlW);
        return y + rowH;
    }

    private float controlWidth(Setting<?> s) {
        if (s instanceof Setting.Bool) return 26;
        if (s instanceof Setting.Num) return 150;
        if (s instanceof Setting.Choice c) {
            if (segmented(c)) { float t = 0; for (String o : c.options) t += Ui.width(o, Ui.SMALL) + 14; return t + 4; }
            float mw = 0; for (String o : c.options) mw = Math.max(mw, Ui.width(o, Ui.SMALL));
            return Math.min(150, mw + 26);
        }
        if (s instanceof Setting.Color) return 64;
        if (s instanceof Setting.Key) return 86;
        if (s instanceof Setting.Text) return 130;
        if (s instanceof Setting.Action a) return Ui.width(a.buttonLabel, Ui.SMALL) + 18;
        return 0;
    }

    private static boolean segmented(Setting.Choice c) {
        if (c.options.length > 3) return false;
        float t = 0; for (String o : c.options) t += Ui.width(o, Ui.SMALL) + 14;
        return t <= 170;
    }

    private void control(GuiGraphicsExtractor g, Setting<?> s, float x, float cy, float w) {
        if (s instanceof Setting.Bool b) {
            float a = anim("tg" + System.identityHashCode(b), b.on() ? 1 : 0);
            toggle(g, x, cy - 6.5f, 26, 13, a);
            hit(x - 4, cy - 10, 34, 20, k -> b.toggle());
        } else if (s instanceof Setting.Num n) {
            String val = n.display();
            float vw = 40;
            float tx = x + vw + 4, tw = w - vw - 4;
            Ui.text(g, val, x + vw - Ui.width(val, Ui.SMALL), cy - Ui.lineH(Ui.SMALL) / 2, Ui.SMALL, Theme.FG2);
            float f = (float) n.fraction();
            boolean hover = hovered(tx - 4, cy - 7, tw + 8, 14) || (drag != null && drag.owner == n);
            Ui.round(g, tx, cy - 1.5f, tw, 3, 1.5f, Theme.OFF);
            Ui.round(g, tx, cy - 1.5f, Math.max(3, tw * f), 3, 1.5f, Theme.ACCENT);
            float kr = hover ? 4.5f : 4f;
            Ui.circleFill(g, tx + tw * f, cy, kr + 0.75f, 0x55000000);
            Ui.circleFill(g, tx + tw * f, cy, kr, Theme.FG);
            final float fx = tx, fw = tw;
            dragHit(tx - 5, cy - 8, tw + 10, 16, n, (mx, my) -> n.setFraction((mx - fx) / fw));
        } else if (s instanceof Setting.Choice c) {
            if (segmented(c)) {
                float bx = x, h = 16;
                Ui.round(g, x, cy - h / 2, w, h, 5, Theme.BG2);
                float ix = x + 2;
                for (int i = 0; i < c.options.length; i++) {
                    String o = c.options[i];
                    float ow = Ui.width(o, Ui.SMALL) + 14;
                    boolean sel = c.index() == i;
                    boolean hv = hovered(ix, cy - h / 2 + 2, ow, h - 4);
                    if (sel) Ui.round(g, ix, cy - h / 2 + 2, ow, h - 4, 4, Theme.ELEV);
                    Ui.text(g, o, ix + 7, cy - Ui.lineH(Ui.SMALL) / 2, Ui.SMALL, sel ? Theme.FG : hv ? Theme.FG2 : Theme.FG3);
                    final int idx = i;
                    hit(ix, cy - h / 2 + 2, ow, h - 4, k -> c.set(idx));
                    ix += ow;
                }
            } else {
                float h = 16;
                boolean hv = hovered(x, cy - h / 2, w, h);
                Ui.hairline(g, x, cy - h / 2, w, h, 5, hv ? 0x38FFFFFF : Theme.LINE_STRONG, Theme.BG2);
                Ui.text(g, Ui.ellipsize(c.label(), Ui.SMALL, w - 22, false), x + 7, cy - Ui.lineH(Ui.SMALL) / 2, Ui.SMALL, Theme.FG);
                chevronDown(g, x + w - 11, cy - 1, Theme.FG2);
                final float dx = x, dy = cy + h / 2 + 2;
                hit(x, cy - h / 2, w, h, k -> {
                    if (k == 1) { c.cycle(1); return; }
                    dropdown = new Dropdown(c, dx, dy, w);
                });
            }
        } else if (s instanceof Setting.Color col) {
            float h = 14, sw = 22;
            boolean hv = hovered(x, cy - h / 2, w, h);
            checker(g, x, cy - h / 2, sw, h);
            Ui.round(g, x, cy - h / 2, sw, h, 4, col.argb());
            Ui.round(g, x, cy - h / 2, sw, h, 4, 0);
            String hex = col.chroma() ? "Rainbow" : String.format("#%06X", col.raw() & 0xFFFFFF);
            Ui.text(g, hex, x + sw + 6, cy - Ui.lineH(Ui.SMALL) / 2, Ui.SMALL, hv ? Theme.FG : Theme.FG2);
            final float ax = x;
            hit(x, cy - h / 2, w, h, k -> picker = new ColorPicker(col, Math.min(ax, px + pw - 176), cy + h / 2 + 3, py + ph));
        } else if (s instanceof Setting.Key k) {
            boolean cap = capturing == k;
            String label = cap ? "Press a key..." : Input.name(k.code());
            float h = 16;
            boolean hv = hovered(x, cy - h / 2, w, h);
            Ui.hairline(g, x, cy - h / 2, w, h, 5, cap ? Theme.ACCENT : hv ? 0x38FFFFFF : Theme.LINE_STRONG, cap ? 0xFF1A2A14 : Theme.BG2);
            Ui.centered(g, Ui.ellipsize(label, Ui.SMALL, w - 8, false), x + w / 2, cy - Ui.lineH(Ui.SMALL) / 2, Ui.SMALL, cap ? Theme.ACCENT : Theme.FG, false);
            hit(x, cy - h / 2, w, h, b -> { blurFields(); capturing = k; });
        } else if (s instanceof Setting.Text t) {
            float h = 16;
            boolean editing = editingText == t && editText.focused;
            TextField tf = editing ? editText : staticField;
            if (!editing) { staticField.set(t.get()); staticField.focused = false; }
            tf.render(g, x, cy - h / 2, w, h, hovered(x, cy - h / 2, w, h));
            hit(x, cy - h / 2, w, h, b -> {
                blurFields();
                editingText = t;
                editText.maxLength = t.maxLength;
                editText.set(t.get());
                editText.focus(true);
            });
        } else if (s instanceof Setting.Action a) {
            ghostButton(g, x, cy - 8, w, 16, a.buttonLabel, a.action);
        }
    }

    // ================================================================== widgets

    private void toggle(GuiGraphicsExtractor g, float x, float y, float w, float h, float t) {
        int track = Theme.mix(Theme.OFF, Theme.ACCENT, t);
        Ui.round(g, x, y, w, h, h / 2, track);
        float r = h / 2 - 1.5f;
        float kx = x + 1.5f + r + (w - 3 - 2 * r) * t;
        Ui.circleFill(g, kx, y + h / 2 + 0.4f, r + 0.4f, 0x40000000);
        Ui.circleFill(g, kx, y + h / 2, r, Theme.mix(0xFFCDD3CF, 0xFFFFFFFF, t));
    }

    private void button(GuiGraphicsExtractor g, float x, float y, float w, float h, String label, boolean primary, Runnable action) {
        boolean hover = hovered(x, y, w, h);
        float a = anim("btn" + label, hover ? 1 : 0);
        if (primary) Ui.round(g, x, y, w, h, 5, Theme.mix(Theme.ACCENT, 0xFF8CE361, a));
        else Ui.hairline(g, x, y, w, h, 5, Theme.LINE_STRONG, Theme.mix(Theme.ELEV, Theme.HOVER, a));
        Ui.centered(g, label, x + w / 2, y + (h - Ui.lineH(Ui.BODY)) / 2, Ui.BODY, primary ? Theme.ACCENT_TEXT : Theme.FG, true);
        hit(x, y, w, h, b -> action.run());
    }

    private void ghostButton(GuiGraphicsExtractor g, float x, float y, float w, float h, String label, Runnable action) {
        boolean hover = hovered(x, y, w, h);
        Ui.hairline(g, x, y, w, h, 4, hover ? 0x38FFFFFF : Theme.LINE_STRONG, hover ? Theme.HOVER : Theme.ELEV);
        Ui.centered(g, label, x + w / 2, y + (h - Ui.lineH(Ui.SMALL)) / 2, Ui.SMALL, hover ? Theme.FG : Theme.FG2, false);
        hit(x, y, w, h, b -> action.run());
    }

    static void checker(GuiGraphicsExtractor g, float x, float y, float w, float h) {
        Ui.round(g, x, y, w, h, 4, 0xFFBFBFBF);
        float c = 3.5f;
        for (float yy = 0; yy < h; yy += c) for (float xx = 0; xx < w; xx += c) {
            if ((((int) (xx / c) + (int) (yy / c)) & 1) == 0) continue;
            Ui.rect(g, x + xx + 0.5f, y + yy + 0.5f, Math.min(c, w - xx - 1), Math.min(c, h - yy - 1), 0xFF8A8A8A);
        }
    }

    private static void chevronLeft(GuiGraphicsExtractor g, float x, float y, int c) {
        for (int i = 0; i < 4; i++) { Ui.rect(g, x + i, y + 3 - i, 1.2f, 1.2f, c); Ui.rect(g, x + i, y + 3 + i, 1.2f, 1.2f, c); }
    }

    private static void chevronDown(GuiGraphicsExtractor g, float x, float y, int c) {
        for (int i = 0; i < 4; i++) { Ui.rect(g, x + i, y + i * 0.75f - 1, 1.2f, 1.2f, c); Ui.rect(g, x + 6 - i, y + i * 0.75f - 1, 1.2f, 1.2f, c); }
    }

    private void scrollbar(GuiGraphicsExtractor g, float x, float y, float h) {
        if (contentH <= viewH + 1) return;
        float th = Math.max(20, h * viewH / contentH);
        float ty = y + (h - th) * (scroll / (contentH - viewH));
        Ui.round(g, x, ty, 2.5f, th, 1.25f, 0x40FFFFFF);
    }

    // ================================================================== state helpers

    private float anim(Object key, float target) {
        float v = hoverAnim.getOrDefault(key, target);
        v = Ui.approach(v, target, 16f);
        hoverAnim.put(key, v);
        return v;
    }

    private boolean hovered(float x, float y, float w, float h) {
        if (picker != null || dropdown != null) return false;
        if (clipped && !(mouseX >= clipX0 && mouseX < clipX1 && mouseY >= clipY0 && mouseY < clipY1)) return false;
        return Ui.inside(mouseX, mouseY, x, y, w, h);
    }

    private void clip(GuiGraphicsExtractor g, float x, float y, float w, float h) {
        clipped = true; clipX0 = x; clipY0 = y; clipX1 = x + w; clipY1 = y + h;
        g.enableScissor((int) x, (int) y, (int) Math.ceil(x + w), (int) Math.ceil(y + h));
    }

    private void unclip(GuiGraphicsExtractor g) { g.disableScissor(); clipped = false; }

    private void clampScroll() {
        float max = Math.max(0, contentH - viewH);
        scrollTarget = Math.max(0, Math.min(max, scrollTarget));
        scroll = Math.max(0, Math.min(max, scroll));
    }

    private void resetScroll() { scroll = scrollTarget = 0; pageAnim = 0; }

    private void blurFields() { search.focus(false); editText.focus(false); editingText = null; capturing = null; }

    // ================================================================== input

    interface Click { void at(int button); }
    interface DragFn { void at(double mx, double my); }
    record Hit(float x, float y, float w, float h, boolean clipped, float cx0, float cy0, float cx1, float cy1, Click click, Object dragOwner, DragFn drag) {
        boolean contains(double mx, double my) {
            if (clipped && !(mx >= cx0 && mx < cx1 && my >= cy0 && my < cy1)) return false;
            return Ui.inside(mx, my, x, y, w, h);
        }
    }
    record Drag(Object owner, DragFn fn) {}

    private void hit(float x, float y, float w, float h, Click c) {
        hits.add(new Hit(x, y, w, h, clipped, clipX0, clipY0, clipX1, clipY1, c, null, null));
    }

    private void dragHit(float x, float y, float w, float h, Object owner, DragFn fn) {
        hits.add(new Hit(x, y, w, h, clipped, clipX0, clipY0, clipX1, clipY1, null, owner, fn));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        double mx = e.x(), my = e.y();
        int button = e.button();
        if (capturing != null) {   // left click cancels, any other mouse button is bound
            if (button >= 1) capturing.set(Input.mouseCode(button));
            capturing = null;
            return true;
        }
        if (picker != null) {
            if (picker.mouseClicked(mx, my)) return true;
            picker = null; return true;
        }
        if (dropdown != null) {
            dropdown.mouseClicked(mx, my);
            dropdown = null; return true;
        }
        boolean wasFocused = search.focused || editText.focused;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (!h.contains(mx, my)) continue;
            if (h.drag != null) { if (button != 0) return true; drag = new Drag(h.dragOwner, h.drag); h.drag.at(mx, my); return true; }
            if (h.click == null) continue;
            if (wasFocused) { search.focus(false); editText.focus(false); }
            h.click.at(button);
            return true;
        }
        blurFields();
        return super.mouseClicked(e, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (picker != null) { picker.mouseDragged(e.x(), e.y()); return true; }
        if (drag != null) { drag.fn.at(e.x(), e.y()); return true; }
        return super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        if (picker != null) picker.mouseReleased();
        drag = null;
        return super.mouseReleased(e);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (dropdown != null) { dropdown.scroll(sy); return true; }
        if (picker != null) return true;
        scrollTarget -= (float) sy * 28;
        clampScroll();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        int key = e.input();
        if (capturing != null) {
            if (e.isEscape()) capturing = null;
            else if (key == InputConstants.KEY_BACKSPACE || key == InputConstants.KEY_DELETE) { capturing.set(0); capturing = null; }
            else { capturing.set(InputConstants.getKey(e).getValue()); capturing = null; }
            return true;
        }
        if (picker != null) {
            if (picker.keyPressed(e)) return true;
            if (e.isEscape()) { picker = null; return true; }
        }
        if (dropdown != null && e.isEscape()) { dropdown = null; return true; }
        if (search.keyPressed(e)) return true;
        if (editText.keyPressed(e)) { if (!editText.focused) editingText = null; return true; }
        if (e.isEscape()) {
            if (open != null) { open = null; resetScroll(); return true; }
            onClose();
            return true;
        }
        if (key == ConfigStore.menuKey() && !isTyping()) { onClose(); return true; }
        // start typing anywhere on the grid = search
        return super.keyPressed(e);
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        if (capturing != null) return true;
        if (picker != null && picker.charTyped(e)) return true;
        if (search.charTyped(e)) return true;
        if (editText.charTyped(e)) return true;
        if (open == null && e.isAllowedChatCharacter() && !Character.isWhitespace(e.codepoint())) {
            search.focus(true);
            return search.charTyped(e);
        }
        return super.charTyped(e);
    }

    // ================================================================== dropdown

    private final class Dropdown {
        final Setting.Choice c;
        final float x, w;
        float y, off;
        Dropdown(Setting.Choice c, float x, float y, float w) {
            this.c = c; this.x = x; this.w = Math.max(w, 90);
            float h = c.options.length * 15 + 4;
            this.y = y + h > py + ph - 6 ? y - h - 22 : y;
        }
        float h() { return Math.min(c.options.length * 15 + 4, 160); }
        void render(GuiGraphicsExtractor g) {
            float h = h();
            Ui.shadow(g, x, y, w, h, 6, 8, 140);
            Ui.hairline(g, x, y, w, h, 6, Theme.LINE_STRONG, Theme.ELEV);
            g.enableScissor((int) x, (int) y + 2, (int) (x + w), (int) (y + h - 2));
            for (int i = 0; i < c.options.length; i++) {
                float iy = y + 2 + i * 15 - off;
                boolean hv = Ui.inside(mouseX, mouseY, x + 2, iy, w - 4, 15);
                if (hv) Ui.round(g, x + 2, iy, w - 4, 15, 4, Theme.HOVER);
                boolean sel = c.index() == i;
                Ui.text(g, c.options[i], x + 9, iy + (15 - Ui.lineH(Ui.SMALL)) / 2, Ui.SMALL, sel ? Theme.ACCENT : Theme.FG);
            }
            g.disableScissor();
        }
        void mouseClicked(double mx, double my) {
            if (!Ui.inside(mx, my, x, y, w, h())) return;
            int i = (int) ((my - y - 2 + off) / 15);
            if (i >= 0 && i < c.options.length) c.set(i);
        }
        void scroll(double sy) { off = Math.max(0, Math.min(c.options.length * 15 + 4 - h(), off - (float) sy * 15)); }
    }
}
