package com.genxworld.client.modules;

import com.genxworld.client.module.Category;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Modules;
import com.genxworld.client.module.Setting;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.Locale;

/** Movement and quality-of-life modules. Performance lives in the separate GenX Performance mod. */
public final class UtilityModules {
    private UtilityModules() {}

    public static void register() {
        Modules.register(new ToggleSprint());
        Modules.register(new ToggleSneak());
        Modules.register(new AutoGG());
        Modules.register(new DeathCoordinates());
    }

    static void chat(String msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui != null) {
            MutableComponent c = Component.literal("[GenX] ").withStyle(ChatFormatting.GREEN).append(Component.literal(msg).withStyle(ChatFormatting.WHITE));
            mc.gui.hud.getChat().addClientSystemMessage(c);
        }
    }

    /** Uses vanilla's toggle-sprint option so it behaves exactly like the game expects. */
    public static final class ToggleSprint extends Module {
        private Boolean before;
        public ToggleSprint() { super("toggle_sprint", "Toggle Sprint", Category.MOVEMENT, "»", "Press sprint once to keep sprinting.", false); }
        @Override public void onEnable() { var o = Minecraft.getInstance().options; before = o.toggleSprint().get(); o.toggleSprint().set(true); }
        @Override public void onDisable() { var o = Minecraft.getInstance().options; o.toggleSprint().set(before != null && before); }
    }

    public static final class ToggleSneak extends Module {
        private Boolean before;
        public ToggleSneak() { super("toggle_sneak", "Toggle Sneak", Category.MOVEMENT, "⇩", "Press sneak once to keep sneaking.", false); }
        @Override public void onEnable() { var o = Minecraft.getInstance().options; before = o.toggleCrouch().get(); o.toggleCrouch().set(true); }
        @Override public void onDisable() { var o = Minecraft.getInstance().options; o.toggleCrouch().set(before != null && before); }
    }

    public static final class AutoGG extends Module {
        final Setting.Choice message = add(new Setting.Choice("Message", 0, "gg", "GG", "gg wp", "Good game!"));
        private static final String[] TRIGGERS = {
            "1st killer", "winner:", "won the game", "you won", "victory!", "#1 victory", "won the match", "you have won",
            "has won the duel", "won the duel", "winner -"
        };
        private long last;
        public AutoGG() { super("auto_gg", "Auto GG", Category.UTILITY, "GG", "Says GG automatically when a match ends.", false); }

        /** Called for every chat line shown. */
        public void onChat(String plain) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.getConnection() == null) return;
            String s = plain.toLowerCase(Locale.ROOT);
            for (String t : TRIGGERS) {
                if (s.contains(t) && System.currentTimeMillis() - last > 8000) {
                    last = System.currentTimeMillis();
                    mc.getConnection().sendChat(message.label());
                    return;
                }
            }
        }
    }

    public static final class DeathCoordinates extends Module {
        private boolean wasDead;
        public DeathCoordinates() { super("death_coords", "Death Coordinates", Category.UTILITY, "☠", "Tells you where you died so you can get your items back.", true); }
        @Override public void onTick(Minecraft mc) {
            LocalPlayer p = mc.player;
            if (p == null) { wasDead = false; return; }
            boolean dead = p.isDeadOrDying();
            if (dead && !wasDead) {
                String dim = p.level().dimension().identifier().getPath().replace('_', ' ');
                chat(String.format("You died at X %d, Y %d, Z %d (%s)", p.getBlockX(), p.getBlockY(), p.getBlockZ(), dim));
            }
            wasDead = dead;
        }
    }
}
