package com.genxworld.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;

import java.util.function.Consumer;
import java.util.function.Predicate;

/** A small single-line text box drawn in the GenX style. */
public final class TextField {
    public String value = "";
    public String placeholder = "";
    public int maxLength = 64;
    public boolean focused;
    public Consumer<String> onChange = s -> {};
    public Predicate<String> filter = s -> true;
    private long focusTime;

    public TextField(String placeholder) { this.placeholder = placeholder; }

    /** Focusing also switches on the game's text input (SDL only sends typed letters while it is on). */
    public void focus(boolean f) {
        if (f == focused) { if (f) focusTime = System.currentTimeMillis(); return; }
        focused = f;
        if (f) focusTime = System.currentTimeMillis();
        try {
            var tim = Minecraft.getInstance().textInputManager();
            if (f) tim.startTextInput(this); else tim.stopTextInput(this);
        } catch (Throwable ignored) {}
    }

    public void set(String v) { value = v == null ? "" : v; }

    public void render(GuiGraphicsExtractor g, float x, float y, float w, float h, boolean hover) {
        int border = focused ? Theme.ACCENT : hover ? 0x38FFFFFF : Theme.LINE_STRONG;
        Ui.hairline(g, x, y, w, h, 5, border, Theme.BG2);
        if (focused) Ui.round(g, x - 1.5f, y - 1.5f, w + 3, h + 3, 6.5f, Theme.ACCENT_SOFT);
        if (focused) Ui.hairline(g, x, y, w, h, 5, border, Theme.BG2);
        float size = Ui.BODY, ty = y + (h - Ui.lineH(size)) / 2f;
        String shown = value;
        float maxW = w - 12;
        while (!shown.isEmpty() && Ui.width(shown, size) > maxW) shown = shown.substring(1);
        if (value.isEmpty() && !focused) Ui.text(g, placeholder, x + 6, ty, size, Theme.FG3);
        else Ui.text(g, shown, x + 6, ty, size, Theme.FG);
        if (focused && ((System.currentTimeMillis() - focusTime) / 530) % 2 == 0) {
            float cx = x + 6 + Ui.width(shown, size) + 0.5f;
            Ui.rect(g, cx, y + 4, 1f / Ui.scale() * 1.5f + 0.25f, h - 8, Theme.ACCENT);
        }
    }

    /** Returns true if the key was used. */
    public boolean keyPressed(KeyEvent e) {
        if (!focused) return false;
        int k = e.input();
        if (e.isPaste()) {
            String clip = Minecraft.getInstance().keyboardHandler.getClipboard();
            insert(clip.replace("\n", " "));
            return true;
        }
        if (e.isCopy()) { Minecraft.getInstance().keyboardHandler.setClipboard(value); return true; }
        if (e.isSelectAll()) return true;
        if (k == InputConstants.KEY_BACKSPACE) {
            if (!value.isEmpty()) {
                String nv;
                if (e.hasControlDown()) {
                    String t = value.stripTrailing();
                    int sp = t.lastIndexOf(' ');
                    nv = sp < 0 ? "" : t.substring(0, sp + 1);
                } else nv = value.substring(0, value.length() - 1);
                change(nv);
            }
            return true;
        }
        if (k == InputConstants.KEY_DELETE) { change(""); return true; }
        if (e.isEscape() || k == InputConstants.KEY_RETURN || k == InputConstants.KEY_TAB) { focus(false); return true; }
        return k != InputConstants.KEY_LSHIFT && k != InputConstants.KEY_RSHIFT;
    }

    public boolean charTyped(CharacterEvent e) {
        if (!focused) return false;
        if (e.isAllowedChatCharacter()) insert(e.codepointAsString());
        return true;
    }

    private void insert(String s) {
        String nv = value + s;
        if (nv.length() > maxLength) nv = nv.substring(0, maxLength);
        change(nv);
    }

    private void change(String nv) {
        if (!filter.test(nv)) return;
        value = nv;
        onChange.accept(nv);
    }
}
