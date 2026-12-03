package com.genxworld.client.ui;

import com.genxworld.client.GenXClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Buttons and branding the GenX mixins add to vanilla screens. */
public final class MenuExtras {
    private MenuExtras() {}

    private static Button button(String label, String tip, int x, int y, int w, Button.OnPress press) {
        return Button.builder(Component.literal(label), press).bounds(x, y, w, 20).tooltip(Tooltip.create(Component.literal(tip))).build();
    }

    public static List<Button> pauseButtons(Screen self, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        int w = 74, gap = 4, total = 4 * w + 3 * gap, x = (width - total) / 2, y = height - 30;
        return List.of(
            button("Mods", "GenX Client mods (Right Shift)", x, y, w, b -> mc.gui.setScreen(new ModMenuScreen(self))),
            button("Edit HUD", "Drag your HUD elements around", x + (w + gap), y, w, b -> mc.gui.setScreen(new HudEditorScreen(self))),
            button("Screenshots", "Open your screenshots folder", x + 2 * (w + gap), y, w,
                b -> ConfirmLinkScreen.confirmLinkNow(self, screenshotsFolder(mc), false)),
            button("genxworld.in", "Open the GEN X WORLD website", x + 3 * (w + gap), y, w,
                ConfirmLinkScreen.confirmLink(self, java.net.URI.create("https://genxworld.in")))
        );
    }

    private static java.net.URI screenshotsFolder(Minecraft mc) {
        java.nio.file.Path dir = mc.gameDirectory.toPath().resolve("screenshots");
        try { java.nio.file.Files.createDirectories(dir); } catch (java.io.IOException ignored) {}
        return dir.toUri();
    }

    public static void renderPauseBranding(GuiGraphicsExtractor g, int width, int height) {
        Gfx.watermark(g, width, height);
    }

    public static List<Button> titleButtons(Screen self, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        return List.of(
            button("Play GEN X WORLD", "Join " + GenXClient.SERVER_IP, 6, 6, 130, b -> joinGenX(self)),
            button("GenX Mods", "Open the GenX Client mod menu", 140, 6, 74, b -> mc.gui.setScreen(new ModMenuScreen(self)))
        );
    }

    public static void renderTitleBranding(GuiGraphicsExtractor g, int width, int height) {
        Gfx.watermark(g, width, height);
    }

    public static void joinGenX(Screen parent) {
        Minecraft mc = Minecraft.getInstance();
        ServerData data = new ServerData(GenXClient.SERVER_NAME, GenXClient.SERVER_IP, ServerData.Type.OTHER);
        ConnectScreen.startConnecting(parent, mc, ServerAddress.parseString(GenXClient.SERVER_IP), data, false, null);
    }

    /** Hook for the CI self-test (see Audit). */
    public static void onTitleShown() { Audit.onTitleShown(); }
}
