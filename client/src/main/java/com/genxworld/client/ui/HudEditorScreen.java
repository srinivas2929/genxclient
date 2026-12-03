package com.genxworld.client.ui;

import com.genxworld.client.config.ConfigStore;
import com.genxworld.client.module.HudModule;
import com.genxworld.client.module.Modules;
import com.genxworld.client.util.Input;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Drag HUD elements, scroll to resize, right-click to toggle their background. */
public class HudEditorScreen extends Screen {
    private static final int SNAP = 4;
    private final Screen parent;
    private final Input.Mouse mouse = new Input.Mouse();
    private HudModule dragging;
    private int offX, offY;
    private boolean snappedX, snappedY;

    public HudEditorScreen(Screen parent) {
        super(Component.literal("Edit HUD"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int y = height - 28, w = 90;
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(width / 2 - w - w / 2 - 4, y, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Mod menu"), b -> minecraft.gui.setScreen(new ModMenuScreen(parent))).bounds(width / 2 - w / 2, y, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Reset layout"), b -> { for (HudModule m : Modules.hud()) m.resetPosition(); })
            .bounds(width / 2 + w / 2 + 4, y, w, 20).build());
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() {
        ConfigStore.save();
        minecraft.gui.setScreen(parent);
    }

    private HudModule at(double x, double y) {
        for (int i = Modules.hud().size() - 1; i >= 0; i--) {
            HudModule m = Modules.hud().get(i);
            if (m.isEnabled() && m.drawnW > 0 && Gfx.inside(x, y, m.screenX(width) - 2, m.screenY(height) - 2, m.drawnW + 4, m.drawnH + 4)) return m;
        }
        return null;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        HudModule m = at(mouseX, mouseY);
        if (m != null) m.scale.nudge(scrollY > 0 ? 1 : -1);
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        mouse.update();
        g.fill(0, 0, width, height, 0x40000000);
        // centre guides
        int guide = 0x30FFFFFF;
        g.fill(width / 2, 0, width / 2 + 1, height, snappedX ? Theme.ACCENT : guide);
        g.fill(0, height / 2, width, height / 2 + 1, snappedY ? Theme.ACCENT : guide);

        if (mouse.leftClicked()) {
            HudModule m = at(mouseX, mouseY);
            if (m != null) { dragging = m; offX = mouseX - m.screenX(width); offY = mouseY - m.screenY(height); }
        }
        if (mouse.rightClicked()) {
            HudModule m = at(mouseX, mouseY);
            if (m != null) m.background.toggle();
        }
        if (dragging != null) {
            if (mouse.leftHeld()) move(dragging, mouseX - offX, mouseY - offY);
            else { dragging = null; snappedX = snappedY = false; ConfigStore.save(); }
        }

        HudModule hovered = dragging != null ? dragging : at(mouseX, mouseY);
        int shown = 0;
        for (HudModule m : Modules.hud()) {
            if (!m.isEnabled()) continue;
            shown++;
            try { m.render(g, font, width, height, true); }
            catch (Throwable t) { continue; }   // one broken element must never take the editor down
            int x = m.screenX(width), y = m.screenY(height);
            boolean h = m == hovered;
            Gfx.outline(g, x - 2, y - 2, m.drawnW + 4, m.drawnH + 4, h ? Theme.ACCENT : 0x70FFFFFF);
            if (h) {
                String label = m.name + "  " + m.scale.v() + "%";
                int ly = y - 13 < 0 ? y + m.drawnH + 4 : y - 13;
                g.fill(x - 2, ly - 1, x + font.width(label) + 4, ly + 10, 0xC0000000);
                g.text(font, label, x + 1, ly + 1, Theme.ACCENT, false);
            }
        }
        String hint = shown == 0 ? "No HUD mods are enabled — enable some in the mod menu."
            : "Drag to move  ·  Scroll to resize  ·  Right-click to toggle background";
        int hw = font.width(hint) + 16;
        Gfx.panel(g, width / 2 - hw / 2, 8, hw, 18, 0xC0000000);
        Gfx.centered(g, hint, width / 2, 13, Theme.TEXT);
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    private void move(HudModule m, int x, int y) {
        int w = m.drawnW, h = m.drawnH;
        snappedX = snappedY = false;
        if (Math.abs(x + w / 2 - width / 2) < SNAP) { x = width / 2 - w / 2; snappedX = true; }
        if (Math.abs(y + h / 2 - height / 2) < SNAP) { y = height / 2 - h / 2; snappedY = true; }
        if (x < SNAP) x = 0;
        if (y < SNAP) y = 0;
        if (x + w > width - SNAP) x = width - w;
        if (y + h > height - SNAP) y = height - h;
        m.x = x / (double) width;
        m.y = y / (double) height;
    }
}
