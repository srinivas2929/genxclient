package com.genxworld.client.modules;

import com.genxworld.client.mixin.ChatComponentAccessor;
import com.genxworld.client.module.Category;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Modules;
import com.genxworld.client.module.Setting;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Custom chat, tab list, scoreboard and UI scale. */
public final class UtilityMods {
    private UtilityMods() {}

    static Minecraft mc() { return Minecraft.getInstance(); }

    // ================================================================== Custom chat

    public static final class CustomChat extends Module {
        final Setting.Bool timestamps = add(new Setting.Bool("Time stamps", true).help("Adds the time each message arrived, like [14:32]."));
        final Setting.Choice timeFormat = add(new Setting.Choice("Time format", 0, "14:32", "14:32:05", "2:32 PM").<Setting.Choice>showIf(timestamps::on).help("How the time is written."));
        final Setting.Color timeColor = add(new Setting.Color("Time colour", 0xFF8A938D, false).<Setting.Color>showIf(timestamps::on).help("Colour of the time stamp."));
        final Setting.Bool stack = add(new Setting.Bool("Stack repeated messages", true).help("When the same message arrives again, shows it once with a counter like (x3) instead of filling your chat."));
        final Setting.Num history = add(new Setting.Num("Chat history", 500, 100, 5000, 100, " lines").help("How many old messages you can scroll back to. Minecraft keeps 100."));

        private String lastPlain;
        private int repeat = 1;

        public CustomChat() {
            super("custom_chat", "Custom Chat", Category.UTILITY, "CHT", "Better chat: time stamps, stacking of repeated messages and a longer history.", true);
        }

        /** Rewrites an incoming chat message (called before it is added). */
        public static Component onMessage(ChatComponent chat, Component msg) {
            CustomChat c = Modules.get(CustomChat.class);
            if (c == null || !c.isEnabled()) return msg;
            Component out = msg;
            if (c.stack.on()) {
                String plain = msg.getString();
                List<GuiMessage> all = ((ChatComponentAccessor) chat).genx$allMessages();
                if (plain.equals(c.lastPlain) && !all.isEmpty()) {
                    c.repeat++;
                    // drop only the previous copy's lines; re-wrapping the whole chat history
                    // (refreshTrimmedMessages) is slow with a long history and caused a hitch
                    GuiMessage old = all.removeFirst();
                    ((ChatComponentAccessor) chat).genx$trimmedMessages().removeIf(l -> l.parent() == old);
                    out = msg.copy().append(Component.literal(" (x" + c.repeat + ")").withStyle(ChatFormatting.GRAY));
                } else {
                    c.repeat = 1;
                    c.lastPlain = plain;
                }
            }
            if (c.timestamps.on()) {
                String fmt = switch (c.timeFormat.index()) { case 1 -> "HH:mm:ss"; case 2 -> "h:mm a"; default -> "HH:mm"; };
                String t = LocalTime.now().format(DateTimeFormatter.ofPattern(fmt, Locale.ROOT));
                MutableComponent ts = Component.literal("[" + t + "] ").withColor(c.timeColor.argb() & 0xFFFFFF);
                out = ts.append(out);
            }
            return out;
        }

        public static int historyLimit(int vanilla) {
            CustomChat c = Modules.get(CustomChat.class);
            return c != null && c.isEnabled() ? Math.max(vanilla, c.history.i()) : vanilla;
        }

        @Override public void onDisable() { lastPlain = null; repeat = 1; }
    }

    // ================================================================== Tab list

    public static final class TabList extends Module {
        final Setting.Bool pingNumbers = add(new Setting.Bool("Ping as numbers", true).help("Shows each player's ping in milliseconds instead of the signal bars."));
        final Setting.Bool colourPing = add(new Setting.Bool("Colour ping", true).<Setting.Bool>showIf(pingNumbers::on).help("Green for good ping, yellow for okay, red for slow."));
        final Setting.Num size = add(new Setting.Num("Size", 1.0, 0.5, 1.5, 0.05, 2, "x").help("Makes the player list bigger or smaller."));
        final Setting.Num offset = add(new Setting.Num("Move down", 0, 0, 100, 2, "px").help("Moves the list lower on the screen."));

        public TabList() {
            super("tab_list", "Tab List", Category.UTILITY, "TAB", "Improve the player list (Tab): real ping numbers, size and position.", false);
        }

        public static boolean replacePing() {
            TabList t = Modules.get(TabList.class);
            return t != null && t.isEnabled() && t.pingNumbers.on();
        }

        public static void drawPing(GuiGraphicsExtractor g, int width, int x, int y, PlayerInfo info) {
            TabList t = Modules.get(TabList.class);
            int ms = info.getLatency();
            String s = ms + "ms";
            int c = !t.colourPing.on() ? 0xFFFFFFFF : ms < 80 ? 0xFF7BD64F : ms < 160 ? 0xFFF3B74A : 0xFFF06560;
            var font = mc().font;
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(x + width - 1, y + 1);
            pose.scale(0.75f, 0.75f);
            g.text(font, s, -font.width(s), 0, c, true);
            pose.popMatrix();
        }

        /** Pose changes wrapped around the vanilla tab list. */
        public static boolean begin(GuiGraphicsExtractor g) {
            TabList t = Modules.get(TabList.class);
            if (t == null || !t.isEnabled() || (t.size.v() == 1.0 && t.offset.i() == 0)) return false;
            var pose = g.pose();
            pose.pushMatrix();
            float cx = g.guiWidth() / 2f;
            pose.translate(cx, t.offset.f());
            pose.scale(t.size.f(), t.size.f());
            pose.translate(-cx, 0);
            return true;
        }
    }

    // ================================================================== Scoreboard

    public static final class Scoreboard extends Module {
        final Setting.Bool show = add(new Setting.Bool("Show scoreboard", true).help("Turn off to hide the scoreboard on the right side completely."));
        final Setting.Bool hideNumbers = add(new Setting.Bool("Hide red numbers", true).help("Hides the score numbers on the right of each line."));
        final Setting.Num size = add(new Setting.Num("Size", 1.0, 0.5, 1.5, 0.05, 2, "x").help("Makes the scoreboard bigger or smaller."));
        final Setting.Num moveY = add(new Setting.Num("Move up / down", 0, -120, 120, 2, "px").help("Moves the scoreboard up (negative) or down (positive)."));
        final Setting.Num moveX = add(new Setting.Num("Move left", 0, 0, 300, 2, "px").help("Moves the scoreboard away from the right edge."));

        public Scoreboard() {
            super("scoreboard", "Scoreboard", Category.UTILITY, "SB", "Hide, resize or move the scoreboard on the right side of the screen, and hide its red numbers.", false);
        }

        public static boolean hidden() { Scoreboard s = Modules.get(Scoreboard.class); return s != null && s.isEnabled() && !s.show.on(); }
        public static boolean hideNumbers() { Scoreboard s = Modules.get(Scoreboard.class); return s != null && s.isEnabled() && s.hideNumbers.on(); }

        public static boolean begin(GuiGraphicsExtractor g) {
            Scoreboard s = Modules.get(Scoreboard.class);
            if (s == null || !s.isEnabled()) return false;
            var pose = g.pose();
            pose.pushMatrix();
            float rx = g.guiWidth(), cy = g.guiHeight() / 2f;
            pose.translate(rx - s.moveX.f(), cy + s.moveY.f());
            pose.scale(s.size.f(), s.size.f());
            pose.translate(-rx, -cy);
            return true;
        }
    }

    // ================================================================== UI scale

    public static final class UiScale extends Module {
        final Setting.Choice hud = add(new Setting.Choice("In-game HUD size", 0, "Normal", "1", "2", "3", "4", "5", "6").help("GUI scale used while you play (hearts, hotbar, chat). Normal = your Minecraft setting."));
        final Setting.Choice menus = add(new Setting.Choice("Menus and inventory size", 0, "Normal", "1", "2", "3", "4", "5", "6").help("GUI scale used in menus, your inventory and chests."));
        final Setting.Bool chatLikeHud = add(new Setting.Bool("Chat uses HUD size", true).help("Opening chat keeps the in-game size, so the chat does not jump."));

        private static Boolean menuMode;

        public UiScale() {
            super("ui_scale", "UI Scaling", Category.UTILITY, "UI", "Use one GUI size while playing and a different one in menus and inventories.", false);
        }

        @Override public void onEnable() { menuMode = null; refresh(mc().gui.screen()); }
        @Override public void onDisable() { menuMode = null; try { mc().resizeGui(); } catch (Throwable ignored) {} }

        /** Called just before a screen opens or closes. */
        public static void refresh(Screen next) {
            UiScale u = Modules.get(UiScale.class);
            if (u == null || !u.isEnabled()) return;
            boolean menu = next != null && !(next instanceof ChatScreen && u.chatLikeHud.on());
            if (menuMode != null && menuMode == menu) return;
            menuMode = menu;
            try { mc().resizeGui(); } catch (Throwable ignored) {}
        }

        /** Replaces Minecraft's calculated GUI scale (0 = keep). */
        public static int override(int calculatedMax) {
            UiScale u = Modules.get(UiScale.class);
            if (u == null || !u.isEnabled() || menuMode == null) return 0;
            int idx = menuMode ? u.menus.index() : u.hud.index();
            if (idx == 0) return 0;
            return Math.min(idx, Math.max(1, calculatedMax));
        }
    }
}
