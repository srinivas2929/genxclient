package com.genxworld.client.ui;

import com.genxworld.client.GenXClient;
import com.genxworld.client.util.Input;
import com.genxworld.client.util.PinnedServer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.minecraft.util.FormattedCharSequence;

import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * GenX multiplayer screen: GEN X WORLD pinned at the top (cannot be deleted, edited or
 * moved), live search, drag-and-drop reordering, double-click to join.
 */
public class ServersScreen extends Screen {
    private static final int ROW_H = 38;
    private static final ExecutorService PING_POOL = Executors.newFixedThreadPool(5, r -> {
        Thread t = new Thread(r, "GenX server pinger");
        t.setDaemon(true);
        return t;
    });

    private final Screen parent;
    private final Input.Mouse mouse = new Input.Mouse();
    private final ServerStatusPinger pinger = new ServerStatusPinger();
    private final Set<ServerData> pinged = Collections.newSetFromMap(new WeakHashMap<>());
    private ServerList servers;
    private EditBox search;
    private Button joinButton, editButton, deleteButton;
    private ServerData editing;

    private int selected = -1;
    private double scroll;
    private int pressIndex = -1, pressY;
    private boolean dragging;
    private long lastClickAt;
    private int lastClickIndex = -1;

    private int lx, lw, top, bottom;

    public ServersScreen(Screen parent) {
        super(Component.translatable("multiplayer.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (servers == null) {
            servers = new ServerList(minecraft);
            servers.load();   // ServerListMixin pins mc.genxworld.in at index 0
        }
        if (PinnedServer.ensure(servers)) servers.save();   // belt and braces
        lw = Math.min(width - 40, 420);
        lx = (width - lw) / 2;
        top = 54;
        bottom = height - 74;

        String old = search == null ? "" : search.getValue();
        search = new EditBox(font, lx + 1, 30, lw - 2, 16, Component.literal("Search"));
        search.setHint(Component.literal("Search servers by name, address or MOTD...").withStyle(ChatFormatting.DARK_GRAY));
        search.setValue(old);
        search.setResponder(s -> scroll = 0);
        addRenderableWidget(search);

        int bw = 100, gap = 4, row1 = height - 56, x1 = width / 2 - (3 * bw + 2 * gap) / 2;
        joinButton = addRenderableWidget(Button.builder(Component.translatable("selectServer.select"), b -> joinSelected()).bounds(x1, row1, bw, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("selectServer.direct"), b -> directConnect()).bounds(x1 + bw + gap, row1, bw, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("selectServer.add"), b -> addServer()).bounds(x1 + 2 * (bw + gap), row1, bw, 20).build());
        int sw = 74, row2 = height - 32, x2 = width / 2 - (4 * sw + 3 * gap) / 2;
        editButton = addRenderableWidget(Button.builder(Component.translatable("selectServer.edit"), b -> editSelected()).bounds(x2, row2, sw, 20).build());
        deleteButton = addRenderableWidget(Button.builder(Component.translatable("selectServer.delete"), b -> deleteSelected()).bounds(x2 + sw + gap, row2, sw, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("selectServer.refresh"), b -> refresh()).bounds(x2 + 2 * (sw + gap), row2, sw, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose()).bounds(x2 + 3 * (sw + gap), row2, sw, 20).build());
        updateButtons();
    }

    @Override public void onClose() { minecraft.gui.setScreen(parent); }

    @Override
    public void removed() {
        pinger.removeAll();
    }

    @Override
    public void tick() {
        pinger.tick();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll -= scrollY * ROW_H / 2.0;
        return true;
    }

    // ------------------------------------------------------------------ data helpers

    private List<Integer> visible() {
        String q = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < servers.size(); i++) {
            ServerData d = servers.get(i);
            if (q.isEmpty() || d.name.toLowerCase(Locale.ROOT).contains(q) || d.ip.toLowerCase(Locale.ROOT).contains(q)
                || (d.motd != null && d.motd.getString().toLowerCase(Locale.ROOT).contains(q))) out.add(i);
        }
        return out;
    }

    private ServerData selectedData() { return selected >= 0 && selected < servers.size() ? servers.get(selected) : null; }

    private void updateButtons() {
        ServerData d = selectedData();
        boolean pinned = PinnedServer.isPinned(d);
        joinButton.active = d != null;
        editButton.active = d != null && !pinned;
        deleteButton.active = d != null && !pinned;
    }

    private void ping(ServerData d) {
        if (!pinged.add(d)) return;
        d.setState(ServerData.State.PINGING);
        d.motd = Component.translatable("multiplayer.status.pinging");
        d.ping = -1L;
        d.playerList = Collections.emptyList();
        PING_POOL.submit(() -> {
            try {
                pinger.pingServer(d, () -> minecraft.execute(() -> {}), () -> {},
                    EventLoopGroupHolder.remote(minecraft.options.useNativeTransport()));
            } catch (UnknownHostException e) {
                d.setState(ServerData.State.UNREACHABLE);
                d.motd = Component.translatable("multiplayer.status.cannot_resolve").withStyle(ChatFormatting.DARK_RED);
            } catch (Exception e) {
                d.setState(ServerData.State.UNREACHABLE);
                d.motd = Component.translatable("multiplayer.status.cannot_connect").withStyle(ChatFormatting.DARK_RED);
            }
        });
    }

    // ------------------------------------------------------------------ actions

    private void connect(ServerData d) {
        ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(d.ip), d, false, null);
    }

    private void joinSelected() { ServerData d = selectedData(); if (d != null) connect(d); }

    private void directConnect() {
        editing = new ServerData(I18n.get("selectServer.defaultName"), "", ServerData.Type.OTHER);
        minecraft.gui.setScreen(new DirectJoinServerScreen(this, ok -> {
            if (ok) connect(editing); else minecraft.gui.setScreen(this);
        }, editing));
    }

    private void addServer() {
        editing = new ServerData(I18n.get("selectServer.defaultName"), "", ServerData.Type.OTHER);
        minecraft.gui.setScreen(new ManageServerScreen(this, Component.translatable("manageServer.add.title"), ok -> {
            if (ok && !PinnedServer.isPinned(editing)) {
                servers.add(editing, false);
                servers.save();
                selected = servers.size() - 1;
            }
            minecraft.gui.setScreen(this);
        }, editing));
    }

    private void editSelected() {
        ServerData d = selectedData();
        if (d == null || PinnedServer.isPinned(d)) return;
        editing = new ServerData(d.name, d.ip, ServerData.Type.OTHER);
        editing.copyFrom(d);
        minecraft.gui.setScreen(new ManageServerScreen(this, Component.translatable("manageServer.edit.title"), ok -> {
            if (ok) {
                d.copyNameIconFrom(editing);
                d.ip = editing.ip;
                servers.save();
                pinged.remove(d);
            }
            minecraft.gui.setScreen(this);
        }, editing));
    }

    private void deleteSelected() {
        ServerData d = selectedData();
        if (d == null || PinnedServer.isPinned(d)) return;
        minecraft.gui.setScreen(new ConfirmScreen(ok -> {
            if (ok) { servers.remove(d); servers.save(); selected = -1; }
            minecraft.gui.setScreen(this);
        }, Component.translatable("selectServer.deleteQuestion"), Component.translatable("selectServer.deleteWarning", d.name),
            Component.translatable("selectServer.deleteButton"), CommonComponents.GUI_CANCEL));
    }

    private void refresh() {
        pinged.clear();
        servers.load();
        if (PinnedServer.ensure(servers)) servers.save();
    }

    // ------------------------------------------------------------------ rendering + input

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        mouse.update();
        Gfx.logo(g, lx, 6, 20);
        g.text(font, title, lx + 26, 12, Theme.TEXT, true);
        String count = servers.size() + " servers";
        g.text(font, count, lx + lw - font.width(count), 12, Theme.TEXT_DIM, false);

        List<Integer> vis = visible();
        int content = vis.size() * ROW_H, viewH = bottom - top;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, content - viewH)));
        g.fill(lx - 2, top - 2, lx + lw + 2, bottom + 2, 0x90000000);
        Gfx.outline(g, lx - 2, top - 2, lw + 4, bottom - top + 4, Theme.LINE);

        boolean inList = Gfx.inside(mouseX, mouseY, lx, top, lw, viewH);
        boolean canReorder = search.getValue().isBlank();

        // --- input: press / double click / drag start
        if (mouse.leftClicked() && inList) {
            int row = (int) ((mouseY - top + scroll) / ROW_H);
            if (row >= 0 && row < vis.size()) {
                int idx = vis.get(row);
                long now = System.currentTimeMillis();
                if (idx == lastClickIndex && now - lastClickAt < 300) { selected = idx; joinSelected(); return; }
                lastClickIndex = idx; lastClickAt = now;
                selected = idx; pressIndex = idx; pressY = mouseY; dragging = false;
                updateButtons();
            }
        }
        if (pressIndex >= 0 && mouse.leftHeld() && !dragging && canReorder && pressIndex > 0
            && !PinnedServer.isPinned(servers.get(pressIndex)) && Math.abs(mouseY - pressY) > 4) dragging = true;
        int dropRow = -1;
        if (dragging) {
            if (mouseY < top + 12) scroll -= 4;   // auto-scroll at the edges
            if (mouseY > bottom - 12) scroll += 4;
            dropRow = Math.max(1, Math.min(vis.size() - 1, (int) Math.round((mouseY - top + scroll) / ROW_H - 0.5)));
        }
        if (mouse.leftReleased()) {
            if (dragging && dropRow >= 1) {
                ServerData moving = servers.get(pressIndex);
                PinnedServer.move(servers, pressIndex, dropRow);
                for (int i = 0; i < servers.size(); i++) if (servers.get(i) == moving) selected = i;
            }
            pressIndex = -1; dragging = false;
            updateButtons();
        }

        // --- rows
        g.enableScissor(lx, top, lx + lw, bottom);
        for (int r = 0; r < vis.size(); r++) {
            int idx = vis.get(r);
            int y = top + r * ROW_H - (int) scroll;
            if (y + ROW_H < top || y > bottom) continue;
            ServerData d = servers.get(idx);
            ping(d);
            boolean ghost = dragging && idx == pressIndex;
            drawRow(g, d, lx, y, lw, idx == selected, !ghost && inList && Gfx.inside(mouseX, mouseY, lx, y, lw, ROW_H), ghost);
        }
        if (dragging && dropRow >= 0) {
            int ly = top + dropRow * ROW_H - (int) scroll;
            g.fill(lx, ly - 1, lx + lw, ly + 1, Theme.ACCENT);
            ServerData d = servers.get(pressIndex);
            drawRow(g, d, lx + 6, mouseY - ROW_H / 2, lw - 12, true, false, false);
        }
        g.disableScissor();
        if (vis.isEmpty()) Gfx.centered(g, "No servers match \"" + search.getValue() + "\"", width / 2, top + 30, Theme.TEXT_DIM);
        if (!canReorder) Gfx.centered(g, "Clear the search to drag servers into a new order", width / 2, bottom + 5, Theme.TEXT_DIM);
        else Gfx.centered(g, "Drag servers to reorder  ·  Double-click to join", width / 2, bottom + 5, Theme.TEXT_DIM);
        if (content > viewH) {
            int barH = Math.max(16, viewH * viewH / content), barY = top + (int) ((viewH - barH) * (scroll / (content - viewH)));
            g.fill(lx + lw + 3, barY, lx + lw + 5, barY + barH, Theme.ACCENT);
        }

        super.extractRenderState(g, mouseX, mouseY, delta);
        Gfx.watermark(g, width, height);
    }

    private void drawRow(GuiGraphicsExtractor g, ServerData d, int x, int y, int w, boolean sel, boolean hover, boolean ghost) {
        boolean pinned = PinnedServer.isPinned(d);
        if (ghost) { g.fill(x, y, x + w, y + ROW_H - 2, 0x30FFFFFF); return; }
        g.fill(x, y, x + w, y + ROW_H - 2, sel ? 0xC0101810 : hover ? 0x40FFFFFF : 0x00000000);
        if (sel) Gfx.outline(g, x, y, w, ROW_H - 2, 0xFFFFFFFF);
        if (pinned) g.fill(x, y, x + 3, y + ROW_H - 2, Theme.ACCENT);
        int ix = x + 4, iy = y + 2;
        if (pinned) Gfx.logo(g, ix, iy, 32);
        else {
            int hue = Math.floorMod(d.name.hashCode(), 360);
            int c = 0xFF000000 | java.awt.Color.HSBtoRGB(hue / 360f, 0.45f, 0.55f);
            g.fill(ix, iy, ix + 32, iy + 32, c);
            String letter = d.name.isEmpty() ? "?" : d.name.substring(0, 1).toUpperCase(Locale.ROOT);
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(ix + 16, iy + 16);
            pose.scale(2f, 2f);
            g.text(font, letter, -font.width(letter) / 2, -4, 0xFFFFFFFF, true);
            pose.popMatrix();
        }
        int tx = ix + 38, tw = w - (tx - x) - 70;
        g.text(font, d.name, tx, y + 3, 0xFFFFFFFF, true);
        if (pinned) {
            int bx = tx + font.width(d.name) + 6;
            g.fill(bx, y + 2, bx + font.width("OFFICIAL") + 6, y + 12, Theme.ACCENT);
            g.text(font, "OFFICIAL", bx + 3, y + 3, Theme.ACCENT_TEXT, false);
        }
        if (d.motd != null) {
            List<FormattedCharSequence> lines = font.split(d.motd, Math.max(40, tw + 60));
            for (int i = 0; i < Math.min(2, lines.size()); i++) g.text(font, lines.get(i), tx, y + 14 + i * 10, 0xFFAAAAAA, false);
        }
        // ping + players (right side)
        String ping;
        int pc;
        if (d.ping < 0) { ping = d.state() == ServerData.State.UNREACHABLE ? "offline" : "…"; pc = 0xFF888888; }
        else { ping = d.ping + " ms"; pc = d.ping < 80 ? 0xFF55FF55 : d.ping < 160 ? 0xFFFFC23A : 0xFFFF5555; }
        g.text(font, ping, x + w - 6 - font.width(ping), y + 3, pc, true);
        if (d.players != null) {
            String pl = d.players.online() + "/" + d.players.max();
            g.text(font, pl, x + w - 6 - font.width(pl), y + 14, 0xFFAAAAAA, false);
        }
        if (pinned && d.ip != null) {
            String ip = GenXClient.SERVER_IP;
            g.text(font, ip, x + w - 6 - font.width(ip), y + 25, Theme.ACCENT, false);
        }
    }
}
