package com.genxworld.client.ui;

import com.genxworld.client.config.ConfigStore;
import com.genxworld.client.module.Category;
import com.genxworld.client.module.HudModule;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Modules;
import com.genxworld.client.module.Setting;
import com.genxworld.client.util.Input;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.KeyEvent;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The GenX Client mod menu (Right Shift). Layout: header (logo, clock, search, close),
 * sidebar (categories, tools, client settings) and a grid of module cards, or the
 * settings page of one module.
 *
 * Mouse input is polled each frame (see {@link Input.Mouse}); key binding capture uses
 * keyPressed. The search box is a vanilla EditBox.
 */
public class ModMenuScreen extends Screen {
    private static final int SIDEBAR_W = 132, HEADER_H = 32, CARD_H = 86, GAP = 6, ROW_H = 24;

    private final Screen parent;
    private final Input.Mouse mouse = new Input.Mouse();
    private EditBox search;

    /** null = all; otherwise a category. */
    private Category category;
    private boolean favouritesOnly;
    private Module editing;
    private double scroll, settingsScroll, sideScroll;
    private int sideTop, sideBottom;
    private Setting.Int draggingSlider;
    private int sliderX, sliderW;
    private Setting.Key waitingKey;
    private boolean waitingMenuKey;

    private int px, py, pw, ph, mx, my;
    private boolean clickConsumed;

    public ModMenuScreen(Screen parent) {
        super(Component.literal("GenX Client"));
        this.parent = parent;
    }

    /** Open straight on a module's settings page. */
    public ModMenuScreen openSettings(Module m) { this.editing = m; return this; }

    public boolean isTyping() { return (search != null && search.isFocused()) || waitingKey != null || waitingMenuKey; }

    @Override
    protected void init() {
        pw = Math.min(width - 16, 680);
        ph = Math.min(height - 16, 400);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        String old = search == null ? "" : search.getValue();
        search = new EditBox(font, px + pw - 196, py + 9, 160, 14, Component.literal("Search"));
        search.setHint(Component.literal("Search mods...").withStyle(ChatFormatting.DARK_GRAY));
        search.setValue(old);
        search.setResponder(s -> scroll = 0);
        addRenderableWidget(search);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean shouldCloseOnEsc() { return waitingKey == null && !waitingMenuKey; }

    @Override
    public void onClose() {
        ConfigStore.save();
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (Gfx.inside(mouseX, mouseY, px, sideTop, SIDEBAR_W + 6, sideBottom - sideTop)) sideScroll -= scrollY * 19;
        else if (editing == null) scroll -= scrollY * 24; else settingsScroll -= scrollY * 24;
        return true;
    }

    // ------------------------------------------------------------------ frame

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        mx = mouseX; my = mouseY;
        mouse.update();
        clickConsumed = false;
        if (draggingSlider != null) {
            if (mouse.leftHeld()) draggingSlider.setFraction((mx - sliderX) / (double) sliderW);
            else draggingSlider = null;
        }
        g.fill(0, 0, width, height, 0x70000000);
        Gfx.panel(g, px - 1, py - 1, pw + 2, ph + 2, Theme.LINE);
        Gfx.panel(g, px, py, pw, ph, Theme.PANEL);
        header(g);
        sidebar(g);
        if (editing == null) grid(g); else settingsPage(g);
        super.extractRenderState(g, mouseX, mouseY, delta);   // search box
    }

    private boolean clicked(int x, int y, int w, int h) {
        if (clickConsumed || !mouse.leftClicked() || !Gfx.inside(mx, my, x, y, w, h)) return false;
        clickConsumed = true;
        return true;
    }

    private boolean hover(int x, int y, int w, int h) { return Gfx.inside(mx, my, x, y, w, h); }

    // ------------------------------------------------------------------ header

    private void header(GuiGraphicsExtractor g) {
        Gfx.logo(g, px + 8, py + 6, 20);
        Gfx.textShadow(g, "GenX Client", px + 34, py + 8, Theme.TEXT);
        Gfx.text(g, "mods & settings", px + 34, py + 18, Theme.TEXT_DIM);
        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd  hh:mm a", Locale.ROOT));
        int tw = font.width(now) + 16, tx = px + 130;
        if (tx + tw < px + pw - 206) {   // only when it fits left of the search box
            Gfx.panel(g, tx, py + 7, tw, 18, Theme.CARD);
            Gfx.text(g, now, tx + 8, py + 12, Theme.TEXT);
        }
        // search frame
        Gfx.panel(g, px + pw - 200, py + 6, 168, 20, Theme.CARD);
        // close
        int cx = px + pw - 26, cy = py + 6;
        boolean h = hover(cx, cy, 20, 20);
        Gfx.panel(g, cx, cy, 20, 20, h ? Theme.DANGER : Theme.CARD);
        Gfx.outline(g, cx, cy, 20, 20, Theme.DANGER);
        Gfx.centered(g, "✕", cx + 10, cy + 6, h ? 0xFFFFFFFF : Theme.DANGER);
        if (clicked(cx, cy, 20, 20)) onClose();
        g.fill(px + 8, py + HEADER_H, px + pw - 8, py + HEADER_H + 1, Theme.LINE);
    }

    // ------------------------------------------------------------------ sidebar

    /** Click inside the scrollable sidebar area only. */
    private boolean sideClicked(int y) {
        return my >= sideTop && my < sideBottom && clicked(px + 8, y, SIDEBAR_W - 6, 17);
    }

    private int sideItem(GuiGraphicsExtractor g, int y, String label, String right, boolean active) {
        int x = px + 8, w = SIDEBAR_W - 6, h = 17;
        boolean hv = hover(x, y, w, h);
        if (active) Gfx.panel(g, x, y, w, h, Theme.ACCENT);
        else if (hv) Gfx.panel(g, x, y, w, h, Theme.CARD_HOVER);
        Gfx.text(g, label, x + 7, y + 5, active ? Theme.ACCENT_TEXT : Theme.TEXT);
        if (right != null) Gfx.text(g, right, x + w - 6 - font.width(right), y + 5, active ? Theme.ACCENT_TEXT : Theme.TEXT_DIM);
        return y + h + 2;
    }

    private void sideLabel(GuiGraphicsExtractor g, int y, String s) { Gfx.text(g, s, px + 12, y, Theme.TEXT_DIM); }

    private void sidebar(GuiGraphicsExtractor g) {
        sideTop = py + HEADER_H + 6;
        sideBottom = py + ph - 20;
        g.enableScissor(px, sideTop, px + SIDEBAR_W + 4, sideBottom);
        int y = sideTop + 2 - (int) sideScroll;
        int start = y;
        sideLabel(g, y, "MODULES"); y += 12;
        int all = Modules.all().size(), on = (int) Modules.all().stream().filter(Module::isEnabled).count();
        boolean allActive = editing == null && category == null && !favouritesOnly;
        if (sideClicked(y)) { category = null; favouritesOnly = false; editing = null; scroll = 0; }
        y = sideItem(g, y, "All", on + "/" + all, allActive);
        long favs = Modules.all().stream().filter(m -> m.favourite).count();
        if (sideClicked(y)) { favouritesOnly = true; category = null; editing = null; scroll = 0; }
        y = sideItem(g, y, "♥ Favourites", String.valueOf(favs), editing == null && favouritesOnly);
        for (Category c : Category.values()) {
            long total = Modules.all().stream().filter(m -> m.category == c).count();
            if (total == 0) continue;
            long en = Modules.all().stream().filter(m -> m.category == c && m.isEnabled()).count();
            if (sideClicked(y)) { category = c; favouritesOnly = false; editing = null; scroll = 0; }
            y = sideItem(g, y, c.label, en + "/" + total, editing == null && !favouritesOnly && category == c);
        }
        y += 6;
        sideLabel(g, y, "TOOLS"); y += 12;
        if (sideClicked(y)) minecraft.gui.setScreen(new HudEditorScreen(this));
        y = sideItem(g, y, "✥ Edit HUD", null, false);
        if (sideClicked(y)) { for (HudModule m : Modules.hud()) m.resetPosition(); ConfigStore.save(); }
        y = sideItem(g, y, "↺ Reset HUD layout", null, false);
        y += 6;
        sideLabel(g, y, "CLIENT"); y += 12;
        if (sideClicked(y)) { waitingMenuKey = true; waitingKey = null; }
        y = sideItem(g, y, "Menu key", waitingMenuKey ? "press..." : Input.keyName(ConfigStore.menuKey()), waitingMenuKey);
        if (sideClicked(y)) { ConfigStore.customServerScreen = !ConfigStore.customServerScreen; ConfigStore.save(); }
        y = sideItem(g, y, "Server list", ConfigStore.customServerScreen ? "GenX" : "Vanilla", false);
        if (sideClicked(y)) { ConfigStore.pauseMenuExtras = !ConfigStore.pauseMenuExtras; ConfigStore.save(); }
        y = sideItem(g, y, "Pause extras", ConfigStore.pauseMenuExtras ? "On" : "Off", false);
        g.disableScissor();
        int contentH = y - start, viewH = sideBottom - sideTop;
        sideScroll = Math.max(0, Math.min(sideScroll, Math.max(0, contentH - viewH + 4)));
        if (contentH > viewH) {   // thin scrollbar
            int barH = Math.max(12, viewH * viewH / contentH), barY = sideTop + (int) ((viewH - barH) * (sideScroll / Math.max(1, contentH - viewH + 4)));
            g.fill(px + SIDEBAR_W + 3, barY, px + SIDEBAR_W + 4, barY + barH, Theme.ACCENT);
        }
        Gfx.text(g, Input.keyName(ConfigStore.menuKey()).toLowerCase(Locale.ROOT) + " to close", px + 12, py + ph - 14, Theme.TEXT_DIM);
        g.fill(px + SIDEBAR_W + 6, py + HEADER_H + 6, px + SIDEBAR_W + 7, py + ph - 8, Theme.LINE);
    }

    // ------------------------------------------------------------------ module grid

    private List<Module> visibleModules() {
        String q = search.getValue().trim().toLowerCase(Locale.ROOT);
        List<Module> out = new ArrayList<>();
        for (Module m : Modules.all()) {
            if (favouritesOnly && !m.favourite) continue;
            if (category != null && m.category != category) continue;
            if (!q.isEmpty() && !(m.name.toLowerCase(Locale.ROOT).contains(q) || m.description.toLowerCase(Locale.ROOT).contains(q)
                || m.category.label.toLowerCase(Locale.ROOT).contains(q))) continue;
            out.add(m);
        }
        out.sort((a, b) -> Boolean.compare(b.favourite, a.favourite));
        return out;
    }

    private void grid(GuiGraphicsExtractor g) {
        int ax = px + SIDEBAR_W + 14, ay = py + HEADER_H + 8, aw = pw - SIDEBAR_W - 22, ah = ph - HEADER_H - 16;
        List<Module> list = visibleModules();
        int cols = Math.max(2, aw / 150);
        int cw = (aw - (cols - 1) * GAP) / cols;
        int rows = (list.size() + cols - 1) / cols;
        int content = rows * (CARD_H + GAP);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, content - ah)));
        if (list.isEmpty()) Gfx.centered(g, "No mods match \"" + search.getValue() + "\"", ax + aw / 2, ay + 40, Theme.TEXT_DIM);

        g.enableScissor(ax, ay, ax + aw, ay + ah);
        boolean inArea = hover(ax, ay, aw, ah);
        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int cx = ax + (i % cols) * (cw + GAP), cy = ay + (i / cols) * (CARD_H + GAP) - (int) scroll;
            if (cy + CARD_H < ay || cy > ay + ah) continue;
            card(g, m, cx, cy, cw, inArea);
        }
        g.disableScissor();
        if (content > ah) {   // scrollbar
            int barH = Math.max(20, ah * ah / content), barY = ay + (int) ((ah - barH) * (scroll / (content - ah)));
            g.fill(ax + aw + 2, ay, ax + aw + 4, ay + ah, 0x40FFFFFF);
            g.fill(ax + aw + 2, barY, ax + aw + 4, barY + barH, Theme.ACCENT);
        }
    }

    private void card(GuiGraphicsExtractor g, Module m, int x, int y, int w, boolean inArea) {
        boolean hv = inArea && hover(x, y, w, CARD_H);
        Gfx.panel(g, x, y, w, CARD_H, hv ? Theme.CARD_HOVER : Theme.CARD);
        if (m.isEnabled()) g.fill(x, y + 2, x + 2, y + CARD_H - 2, Theme.ACCENT);
        String name = m.name;
        while (font.width(name) > w - 34 && name.length() > 3) name = name.substring(0, name.length() - 2);
        if (!name.equals(m.name)) name = name + "…";
        Gfx.text(g, name, x + 8, y + 8, Theme.TEXT);
        // favourite heart
        int hx = x + w - 20, hy = y + 4;
        boolean hh = inArea && hover(hx, hy, 16, 14);
        Gfx.panel(g, hx, hy, 16, 14, hh ? Theme.LINE : Theme.PANEL_2);
        Gfx.centered(g, "♥", hx + 8, hy + 3, m.favourite ? Theme.DANGER : Theme.TEXT_DIM);
        if (inArea && clicked(hx, hy, 16, 14)) { m.favourite = !m.favourite; ConfigStore.save(); }
        // glyph
        var pose = g.pose();
        pose.pushMatrix();
        float s = m.glyph.length() > 2 ? 1.6f : 2.4f;
        pose.translate(x + w / 2f, y + 34);
        pose.scale(s, s);
        g.text(font, m.glyph, -font.width(m.glyph) / 2, -4, m.isEnabled() ? Theme.ACCENT : Theme.TEXT_DIM, false);
        pose.popMatrix();
        // gear + toggle bar
        int by = y + CARD_H - 24;
        boolean gh = inArea && hover(x + 8, by, 18, 16);
        Gfx.panel(g, x + 8, by, 18, 16, gh ? Theme.LINE : Theme.PANEL_2);
        Gfx.centered(g, "⚙", x + 17, by + 4, Theme.TEXT);
        if (inArea && clicked(x + 8, by, 18, 16)) { editing = m; settingsScroll = 0; }
        int tx = x + 30, tw = w - 38;
        boolean th = inArea && hover(tx, by, tw, 16);
        int bg = m.isEnabled() ? (th ? 0xFF9CF04F : Theme.ACCENT) : (th ? 0xFF2E372B : Theme.OFF);
        Gfx.panel(g, tx, by, tw, 16, bg);
        Gfx.centered(g, m.isEnabled() ? "Enabled" : "Disabled", tx + tw / 2, by + 4, m.isEnabled() ? Theme.ACCENT_TEXT : Theme.TEXT_DIM);
        if (inArea && clicked(tx, by, tw, 16)) m.toggle();
        // clicking the card body also opens settings
        if (inArea && clicked(x, y, w, CARD_H - 26)) { editing = m; settingsScroll = 0; }
    }

    // ------------------------------------------------------------------ settings page

    private void settingsPage(GuiGraphicsExtractor g) {
        Module m = editing;
        int ax = px + SIDEBAR_W + 14, ay = py + HEADER_H + 8, aw = pw - SIDEBAR_W - 22, ah = ph - HEADER_H - 16;
        // top bar
        boolean bh = hover(ax, ay, 54, 18);
        Gfx.panel(g, ax, ay, 54, 18, bh ? Theme.LINE : Theme.CARD);
        Gfx.text(g, "‹ Back", ax + 10, ay + 5, Theme.TEXT);
        if (clicked(ax, ay, 54, 18)) { editing = null; return; }
        Gfx.textShadow(g, m.name, ax + 64, ay + 5, Theme.TEXT);
        Gfx.text(g, m.category.label, ax + 70 + font.width(m.name), ay + 5, Theme.TEXT_DIM);
        int tw = 70, tx = ax + aw - tw;
        Gfx.panel(g, tx, ay, tw, 18, m.isEnabled() ? Theme.ACCENT : Theme.OFF);
        Gfx.centered(g, m.isEnabled() ? "Enabled" : "Disabled", tx + tw / 2, ay + 5, m.isEnabled() ? Theme.ACCENT_TEXT : Theme.TEXT_DIM);
        if (clicked(tx, ay, tw, 18)) m.toggle();
        int y = ay + 26;
        for (FormattedCharSequence line : font.split(Component.literal(m.description), aw)) {
            g.text(font, line, ax, y, Theme.TEXT_DIM, false);
            y += 10;
        }
        y += 6;
        g.fill(ax, y, ax + aw, y + 1, Theme.LINE);
        y += 6;

        int listTop = y, listH = ay + ah - y;
        int rows = m.settings.size() + (m instanceof HudModule ? 1 : 0);
        int content = rows * ROW_H;
        settingsScroll = Math.max(0, Math.min(settingsScroll, Math.max(0, content - listH)));
        g.enableScissor(ax, listTop, ax + aw, listTop + listH);
        int ry = listTop - (int) settingsScroll;
        if (m.settings.isEmpty()) Gfx.text(g, "This mod has no settings — just enable it.", ax, ry + 4, Theme.TEXT_DIM);
        for (Setting<?> s : m.settings) {
            if (ry + ROW_H >= listTop && ry <= listTop + listH) settingRow(g, s, ax, ry, aw, hover(ax, listTop, aw, listH));
            ry += ROW_H;
        }
        if (m instanceof HudModule hud) {
            boolean inList = hover(ax, listTop, aw, listH);
            int bw = 110;
            boolean h1 = inList && hover(ax, ry + 3, bw, 18), h2 = inList && hover(ax + bw + 6, ry + 3, bw, 18);
            Gfx.panel(g, ax, ry + 3, bw, 18, h1 ? Theme.LINE : Theme.CARD);
            Gfx.centered(g, "✥ Edit HUD", ax + bw / 2, ry + 8, Theme.TEXT);
            Gfx.panel(g, ax + bw + 6, ry + 3, bw, 18, h2 ? Theme.LINE : Theme.CARD);
            Gfx.centered(g, "↺ Reset position", ax + bw + 6 + bw / 2, ry + 8, Theme.TEXT);
            if (inList && clicked(ax, ry + 3, bw, 18)) minecraft.gui.setScreen(new HudEditorScreen(this));
            if (inList && clicked(ax + bw + 6, ry + 3, bw, 18)) { hud.resetPosition(); ConfigStore.save(); }
        }
        g.disableScissor();
    }

    private void settingRow(GuiGraphicsExtractor g, Setting<?> s, int x, int y, int w, boolean inList) {
        if (inList && hover(x, y, w, ROW_H)) g.fill(x - 2, y, x + w, y + ROW_H, 0x18FFFFFF);
        Gfx.text(g, s.name, x + 2, y + 8, Theme.TEXT);
        int right = x + w - 4;
        if (s instanceof Setting.Bool b) {
            int sx = right - 28, sy = y + 6;
            Gfx.panel(g, sx, sy, 28, 12, b.on() ? Theme.ACCENT : Theme.OFF);
            g.fill(b.on() ? sx + 16 : sx + 2, sy + 2, b.on() ? sx + 26 : sx + 12, sy + 10, 0xFFFFFFFF);
            if (inList && clicked(x, y, w, ROW_H)) b.toggle();
        } else if (s instanceof Setting.Int n) {
            int sw = 130, sx = right - sw, sy = y + 10;
            String v = n.v() + n.suffix;
            Gfx.text(g, v, sx - 8 - font.width(v), y + 8, Theme.ACCENT);
            g.fill(sx, sy, sx + sw, sy + 4, Theme.OFF);
            int fx = sx + (int) Math.round(n.fraction() * sw);
            g.fill(sx, sy, fx, sy + 4, Theme.ACCENT);
            g.fill(fx - 2, sy - 3, fx + 3, sy + 7, 0xFFFFFFFF);
            if (inList && clicked(sx - 4, y, sw + 8, ROW_H)) { draggingSlider = n; sliderX = sx; sliderW = sw; n.setFraction((mx - sx) / (double) sw); }
        } else if (s instanceof Setting.Color c) {
            int bw = 110, bx = right - bw;
            choiceBox(g, c, bx, y + 4, bw, inList);
            g.fill(bx - 18, y + 6, bx - 6, y + 18, 0xFF000000);
            g.fill(bx - 17, y + 7, bx - 7, y + 17, c.argb());
        } else if (s instanceof Setting.Choice c) {
            choiceBox(g, c, right - 110, y + 4, 110, inList);
        } else if (s instanceof Setting.Key k) {
            int bw = 100, bx = right - bw;
            boolean waiting = waitingKey == k;
            Gfx.panel(g, bx, y + 4, bw, 16, waiting ? Theme.ACCENT : Theme.CARD);
            Gfx.centered(g, waiting ? "Press a key…" : Input.keyName(k.code()), bx + bw / 2, y + 8, waiting ? Theme.ACCENT_TEXT : Theme.TEXT);
            if (inList && clicked(bx, y + 4, bw, 16)) { waitingKey = k; waitingMenuKey = false; }
        }
    }

    private void choiceBox(GuiGraphicsExtractor g, Setting.Choice c, int x, int y, int w, boolean inList) {
        Gfx.panel(g, x, y, w, 16, Theme.CARD);
        boolean l = inList && hover(x, y, 16, 16), r = inList && hover(x + w - 16, y, 16, 16);
        Gfx.centered(g, "‹", x + 8, y + 4, l ? Theme.ACCENT : Theme.TEXT_DIM);
        Gfx.centered(g, "›", x + w - 8, y + 4, r ? Theme.ACCENT : Theme.TEXT_DIM);
        Gfx.centered(g, c.label(), x + w / 2, y + 4, Theme.TEXT);
        if (inList && clicked(x, y, w / 2, 16)) c.cycle(-1);
        else if (inList && clicked(x + w / 2, y, w - w / 2, 16)) c.cycle(1);
    }

    // ------------------------------------------------------------------ key binding capture

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (waitingKey == null && !waitingMenuKey) return super.keyPressed(event);
        int k = event.key();
        if (k == InputConstants.KEY_ESCAPE) { waitingKey = null; waitingMenuKey = false; return true; }
        int code = (k == InputConstants.KEY_BACKSPACE || k == InputConstants.KEY_DELETE) ? 0 : k;
        if (waitingMenuKey) { if (code != 0) ConfigStore.setMenuKey(code); waitingMenuKey = false; ConfigStore.save(); }
        else { waitingKey.set(code); waitingKey = null; }
        return true;
    }
}
