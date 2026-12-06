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
public class ModMenuScreen extends Screen implements Nav.GenXScreen {
    private static final float PAD = 12;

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
    private boolean leftDown;
    private ColorPicker picker;
    private Dropdown dropdown;
    private int mouseX, mouseY;
    private float clipX0, clipY0, clipX1, clipY1;
    private boolean clipped;

    public ModMenuScreen(Screen parent) {
        super(Component.literal("Mods"));
        this.parent = parent;
        search.onChange = s -> { scrollTarget = 0; };
        search.maxLength = 40;
        editText.onChange = s -> { if (editingText != null) editingText.set(s); };
    }

    private boolean direct;             // opened straight on a settings page: Esc goes back to where we came from
    public ModMenuScreen openSettings(Module m) { this.open = m; return this; }
    public ModMenuScreen openSettingsDirect(Module m) { this.open = m; this.direct = true; return this; }

    /**
     * CI self-test: drives the open settings page with synthetic mouse and keyboard events,
     * the same way the game delivers them. Returns a list of problems (empty = all good).
     */
    java.util.List<String> selfTest() {
        java.util.List<String> bad = new ArrayList<>();
        var left = new net.minecraft.client.input.MouseButtonInfo(Input.LEFT, 0);
        // 1. slider: press at the left end, drag to the right end, release
        Hit slider = null;
        for (Hit h : hits) if (h.drag != null && h.dragOwner instanceof Setting.Num) { slider = h; break; }
        if (slider == null) bad.add("no slider found on the settings page");
        else {
            Setting.Num n = (Setting.Num) slider.dragOwner;
            double before = n.v();
            double cy = slider.y + slider.h / 2;
            mouseClicked(new MouseButtonEvent(slider.x + 1, cy, left), false);
            mouseDragged(new MouseButtonEvent(slider.x + slider.w - 1, cy, left), slider.w, 0);
            double during = n.v();
            mouseReleased(new MouseButtonEvent(slider.x + slider.w - 1, cy, left));
            if (Math.abs(during - n.max) > (n.max - n.min) * 0.05) bad.add("slider '" + n.name + "' did not follow the drag (" + before + " -> " + during + ")");
            if (drag != null || leftDown) bad.add("slider drag did not end on release");
            n.reset();
        }
        // 2. keybind: start capturing, press Esc -> None, screen stays open
        Setting.Key key = null;
        for (Module m : Modules.all()) for (Setting<?> st : m.settings) if (st instanceof Setting.Key k) { key = k; break; }
        if (key != null) {
            int was = key.code();
            key.set(InputConstants.KEY_B);
            capturing = key;
            keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0));
            if (key.code() != 0) bad.add("Esc while choosing a key did not set it to None");
            if (minecraft.gui.screen() != this) bad.add("Esc while choosing a key closed the menu");
            key.set(was);
        }
        // 3. typing into the search box
        search.focus(true);
        for (char c : "fps".toCharArray()) charTyped(new CharacterEvent(c));
        if (!"fps".equals(search.value)) bad.add("typing into search gave '" + search.value + "'");
        search.value = "";
        search.focus(false);
        return bad;
    }
    @Override public Screen parentScreen() { return parent; }

    /** True while the user is typing or binding a key (the menu key must not close the menu). */
    public boolean isTyping() { return search.focused || editText.focused || capturing != null || (picker != null && picker.typing()); }

    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public void onClose() { blurFields(); ConfigStore.save(); minecraft.gui.setScreen(parent); }
    @Override public void removed() { blurFields(); super.removed(); }

    // ================================================================== layout

    private float px, py, pw, ph;

    private float topY, barH = 22;

    private void layout() {
        pw = Math.min(width - 20, 640);
        float total = Math.min(height - 16, 420);
        topY = (height - total) / 2f;
        px = (width - pw) / 2f;
        py = topY + barH + 6;
        ph = total - barH - 6;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        Anim.frame();
        mouseX = mx; mouseY = my;
        // sliders follow the mouse while the button is held (works even if drag events are not delivered)
        // (vanilla's MouseHandler.isLeftPressed() stays false when a screen handles the click,
        // so the button state is tracked here instead)
        if (drag != null && leftDown) drag.fn.at(mx, my);
        if (picker != null && leftDown) picker.mouseDragged(mx, my);
        hits.clear();
        layout();
        scroll = Ui.approach(scroll, scrollTarget, 18f);

        drawTopBar(g);
        Ui.rect(g, px, py, pw, ph, Theme.BG);
        frame(g, px, py, pw, ph, Theme.LINE_STRONG);
        if (open != null) drawSettingsPage(g, px, py, pw, ph, open);
        else drawGrid(g, px, py, pw, ph);

        if (dropdown != null || picker != null) g.nextStratum();
        if (dropdown != null) dropdown.render(g);
        if (picker != null) picker.render(g, mx, my);
    }

    static void frame(GuiGraphicsExtractor g, float x, float y, float w, float h, int c) {
        Ui.rect(g, x, y, w, 1, c); Ui.rect(g, x, y + h - 1, w, 1, c);
        Ui.rect(g, x, y, 1, h, c); Ui.rect(g, x + w - 1, y, 1, h, c);
    }

    // ================================================================== top bar

    private void drawTopBar(GuiGraphicsExtractor g) {
        float x = px, y = topY;
        // "MOD MENU" tab
        String label = "MOD MENU";
        float tw = Ui.width(label, 9) + 26;
        boolean th = hovered(x, y, tw, barH);
        Ui.rect(g, x, y, tw, barH, th ? Theme.ACCENT_STRONG : Theme.ACCENT);
        Icons.grid(g, x + 7, y + 7, Theme.ACCENT_TEXT);
        Ui.text(g, label, x + 18, y + (barH - Ui.lineH(9)) / 2 + 1, 9, Theme.ACCENT_TEXT);
        hit(x, y, tw, barH, b -> { open = null; category = null; resetScroll(); });
        float bx = x + tw + 4;
        bx = iconButton(g, bx, y, "settings", "Client settings", () -> { open = Modules.clientSettings(); resetScroll(); });
        bx = iconButton(g, bx, y, "hud", "Edit HUD", () -> minecraft.gui.setScreen(new HudEditorScreen(Nav.root(this))));
        iconButton(g, bx, y, "waypoints", "Waypoints", () -> {
            var wp = Modules.get(com.genxworld.client.modules.Waypoints.class);
            if (wp != null) minecraft.gui.setScreen(new WaypointScreen(this, wp));
        });
        // close
        float cx = px + pw - barH;
        boolean ch = hovered(cx, y, barH, barH);
        Ui.rect(g, cx, y, barH, barH, ch ? Theme.HOVER : Theme.CARD);
        frame(g, cx, y, barH, barH, Theme.LINE_STRONG);
        Icons.cross(g, cx + barH / 2f, y + barH / 2f, ch ? Theme.FG : Theme.FG2);
        hit(cx, y, barH, barH, b -> onClose());
    }

    private float iconButton(GuiGraphicsExtractor g, float x, float y, String icon, String tip, Runnable r) {
        float w = barH;
        boolean h = hovered(x, y, w, barH);
        Ui.rect(g, x, y, w, barH, h ? Theme.HOVER : Theme.CARD);
        frame(g, x, y, w, barH, Theme.LINE_STRONG);
        int c = h ? Theme.FG : Theme.FG2;
        switch (icon) {
            case "settings" -> Icons.gear(g, x + w / 2f, y + barH / 2f, c);
            case "hud" -> Icons.layout(g, x + 6, y + 6, c);
            default -> Icons.pin(g, x + w / 2f, y + barH / 2f, c);
        }
        if (h) g.setTooltipForNextFrame(font, Component.literal(tip), mouseX, mouseY);
        hit(x, y, w, barH, b -> r.run());
        return x + w + 4;
    }

    // ================================================================== grid of mods

    private List<Module> filtered() {
        String q = search.value.trim().toLowerCase(Locale.ROOT);
        List<Module> out = new ArrayList<>();
        for (Module m : Modules.visible()) {
            if (category != null && m.category != category) continue;
            if (!q.isEmpty() && !(m.name.toLowerCase(Locale.ROOT).contains(q) || m.description.toLowerCase(Locale.ROOT).contains(q))) continue;
            out.add(m);
        }
        return out;
    }

    private boolean confirmReset;
    private Module hoverCard;
    private long hoverSince;

    private void drawGrid(GuiGraphicsExtractor g, float x, float y, float w, float h) {
        float cy = y + 9, cx = x + 9, chipH = 16;
        // category chips
        cx = chip(g, cx, cy, chipH, "All", category == null, () -> { category = null; resetScroll(); });
        for (Category c : Category.values()) {
            boolean any = false;
            for (Module m : Modules.visible()) if (m.category == c) { any = true; break; }
            if (!any) continue;
            final Category cat = c;
            cx = chip(g, cx, cy, chipH, c.label, category == c, () -> { category = cat; resetScroll(); });
        }
        // search + reset on the right (wrap below the chips if there is no room)
        float sw = Math.min(130, w * 0.3f);
        float sx = x + w - 9 - sw, sy = cy;
        String resetLabel = confirmReset ? "Sure?" : "Reset";
        float rw = Ui.width(resetLabel, 9) + 12;
        if (sx - rw - 4 < cx) { sy = cy + chipH + 5; }
        search.render(g, sx, sy, sw, chipH, hovered(sx, sy, sw, chipH));
        hit(sx, sy, sw, chipH, b -> { blurFields(); search.focus(true); });
        float rx = sx - rw - 4;
        boolean rh = hovered(rx, sy, rw, chipH);
        Ui.rect(g, rx, sy, rw, chipH, confirmReset ? 0xFF5A2020 : rh ? Theme.HOVER : Theme.CARD);
        frame(g, rx, sy, rw, chipH, Theme.LINE_STRONG);
        Ui.text(g, resetLabel, rx + 6, sy + (chipH - Ui.lineH(9)) / 2 + 1, 9, Theme.FG);
        hit(rx, sy, rw, chipH, b -> {
            if (!confirmReset) { confirmReset = true; return; }
            confirmReset = false;
            for (Module m : Modules.visible()) { m.resetSettings(); m.setEnabled(m.defaultOn()); }
            for (var hm : Modules.hud()) hm.resetPosition();
            GenXClient.markDirty();
        });
        if (!rh && confirmReset && mouseX >= 0 && !hovered(rx - 2, sy - 2, rw + 4, chipH + 4) && leftDown) confirmReset = false;

        float top = Math.max(cy, sy) + chipH + 9, left = x + 9, areaW = w - 18 - 6, areaH = h - (top - y) - 9;
        viewH = areaH;
        List<Module> mods = filtered();
        float gap = 6, minW = 104;
        int cols = Math.max(1, (int) ((areaW + gap) / (minW + gap)));
        float cardW = (areaW - gap * (cols - 1)) / cols, cardH = Math.min(cardW * 0.72f, 96);
        cardH = Math.max(cardH, 74);
        int rows = (mods.size() + cols - 1) / cols;
        contentH = rows * (cardH + gap) - gap;
        clampScroll();
        clip(g, left, top, areaW + 6, areaH);
        for (int i = 0; i < mods.size(); i++) {
            int r = i / cols, c = i % cols;
            float x2 = left + c * (cardW + gap), y2 = top + r * (cardH + gap) - scroll;
            if (y2 + cardH < top - 2 || y2 > top + areaH + 2) continue;
            card(g, mods.get(i), x2, y2, cardW, cardH);
        }
        if (mods.isEmpty()) Ui.centered(g, "No mods match your search.", left + areaW / 2, top + 20, 9, Theme.FG3, false);
        unclip(g);
        scrollbar(g, left + areaW + 3, top, areaH);
    }

    private float chip(GuiGraphicsExtractor g, float x, float y, float h, String label, boolean active, Runnable r) {
        float w = Ui.width(label, 9) + 14;
        boolean hv = hovered(x, y, w, h);
        Ui.rect(g, x, y, w, h, active ? Theme.ACCENT : hv ? Theme.HOVER : Theme.CARD);
        if (!active) frame(g, x, y, w, h, Theme.LINE_STRONG);
        Ui.text(g, label, x + 7, y + (h - Ui.lineH(9)) / 2 + 1, 9, active ? Theme.ACCENT_TEXT : hv ? Theme.FG : Theme.FG2);
        hit(x, y, w, h, b -> r.run());
        return x + w + 4;
    }

    private void card(GuiGraphicsExtractor g, Module m, float x, float y, float w, float h) {
        boolean on = m.isEnabled();
        boolean hover = hovered(x, y, w, h);
        Ui.rect(g, x, y, w, h, hover ? Theme.CARD_HOVER : Theme.CARD);
        frame(g, x, y, w, h, on ? Theme.ACCENT_LINE : Theme.LINE_STRONG);
        Ui.text(g, Ui.ellipsize(m.name, 9, w - 12, false), x + 7, y + 7, 9, Theme.FG);
        // picture in the middle
        float iconY = y + 20, iconH = h - 20 - 24;
        Icons.module(g, m, x + w / 2f, iconY + iconH / 2f, on);
        // bottom row: settings gear + state button
        float by = y + h - 22, bh = 16;
        float gx = x + 6;
        if (m.hasSettings()) {
            boolean gh = hovered(gx, by, bh, bh);
            Ui.rect(g, gx, by, bh, bh, gh ? Theme.HOVER : Theme.ELEV);
            Icons.gear(g, gx + bh / 2f, by + bh / 2f, gh ? Theme.FG : Theme.FG2);
            if (gh) g.setTooltipForNextFrame(font, Component.literal("Settings"), mouseX, mouseY);
        }
        float sx = gx + bh + 4, sw = x + w - 6 - sx;
        boolean sh = hovered(sx, by, sw, bh);
        Ui.rect(g, sx, by, sw, bh, on ? (sh ? Theme.ACCENT_STRONG : Theme.ACCENT) : (sh ? Theme.HOVER : Theme.ELEV));
        String st = on ? "Enabled" : "Disabled";
        Ui.centered(g, st, sx + sw / 2, by + (bh - Ui.lineH(9)) / 2 + 1, 9, on ? Theme.ACCENT_TEXT : Theme.FG2, false);
        hit(x, y, w, h, b -> {
            if (b == Input.RIGHT && m.hasSettings()) { open = m; resetScroll(); return; }
            m.toggle();
        });
        if (m.hasSettings()) hit(gx, by, bh, bh, b -> { open = m; resetScroll(); });
        if (hover && !sh) {
            if (hoverCard != m) { hoverCard = m; hoverSince = System.currentTimeMillis(); }
            else if (System.currentTimeMillis() - hoverSince > 900) g.setTooltipForNextFrame(font, font.split(Component.literal(m.description), 200), mouseX, mouseY);
        }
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
        Ui.text(g, m.name, hx, y + 28, 9, Theme.FG);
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
        float cy = top - scroll;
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
                    if (k == Input.RIGHT) { c.cycle(1); return; }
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
            Ui.hairline(g, x, cy - h / 2, w, h, 5, cap ? Theme.ACCENT : hv ? 0x38FFFFFF : Theme.LINE_STRONG, cap ? Theme.ACCENT_SOFT : Theme.BG2);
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
        if (primary) Ui.round(g, x, y, w, h, 5, Theme.mix(Theme.ACCENT, Theme.ACCENT_STRONG, a));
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
        if (button == Input.LEFT) leftDown = true;
        if (capturing != null) {   // left click cancels, any other mouse button (right, middle, side buttons) is bound
            if (button != Input.LEFT) capturing.set(Input.mouseCode(button));
            capturing = null;
            return true;
        }
        if (picker != null) {
            if (picker.mouseClicked(mx, my)) return true;
            picker.close(); picker = null; return true;
        }
        if (dropdown != null) {
            dropdown.mouseClicked(mx, my);
            dropdown = null; return true;
        }
        boolean wasFocused = search.focused || editText.focused;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (!h.contains(mx, my)) continue;
            if (h.drag != null) { if (button != Input.LEFT) return true; drag = new Drag(h.dragOwner, h.drag); h.drag.at(mx, my); return true; }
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
        if (e.button() == Input.LEFT) leftDown = false;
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
            if (e.isEscape()) { capturing.set(0); capturing = null; }   // Esc clears the bind (None)
            else if (key == InputConstants.KEY_BACKSPACE || key == InputConstants.KEY_DELETE) { capturing.set(0); capturing = null; }
            else { capturing.set(InputConstants.getKey(e).getValue()); capturing = null; }
            return true;
        }
        if (picker != null) {
            if (picker.keyPressed(e)) return true;
            if (e.isEscape()) { picker.close(); picker = null; return true; }
        }
        if (dropdown != null && e.isEscape()) { dropdown = null; return true; }
        if (search.keyPressed(e)) return true;
        if (editText.keyPressed(e)) { if (!editText.focused) editingText = null; return true; }
        if (e.isEscape()) {
            if (open != null && !direct) { open = null; resetScroll(); return true; }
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
