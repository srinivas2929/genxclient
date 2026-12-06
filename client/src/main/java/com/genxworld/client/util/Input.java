package com.genxworld.client.util;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

import java.util.HashMap;
import java.util.Map;

/**
 * Key and mouse state for GenX keybinds. Minecraft 26.3 runs on SDL, so keyboard codes are
 * {@link InputConstants} KEY_* values. Mouse buttons are stored as {@code -100 - button}.
 */
public final class Input {
    private static final boolean[] mouse = new boolean[16];
    private static final Map<Integer, Boolean> prev = new HashMap<>();

    private Input() {}

    /** Minecraft 26.3 (SDL) numbers mouse buttons from 1: left = 1, middle = 2, right = 3. */
    public static final int LEFT = 1, MIDDLE = 2, RIGHT = 3;

    public static int mouseCode(int button) { return -100 - button; }
    public static boolean isMouseCode(int code) { return code <= -100; }

    /** Called from the MouseHandler mixin for every button press/release. */
    public static void onMouseButton(int button, boolean down) {
        if (button >= 0 && button < mouse.length) mouse[button] = down;
    }

    /** Is the key/button held right now (only while no screen is open, so typing never triggers binds)? */
    public static boolean held(int code) {
        if (code == 0) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() != null) return false;
        return down(code);
    }

    /** Raw state, also while a screen is open. */
    public static boolean down(int code) {
        if (code == 0) return false;
        if (isMouseCode(code)) {
            int b = -100 - code;
            return b >= 0 && b < mouse.length && mouse[b];
        }
        try { return InputConstants.isKeyDown(code); } catch (Throwable t) { return false; }
    }

    /**
     * True once on the tick a bind goes down while no screen is open (call once per tick per
     * code). Edges are tracked on the raw key state, so the key that closes a menu does not
     * open it again on the next tick.
     */
    public static boolean pressed(int code) {
        if (code == 0) return false;
        boolean now = down(code);
        Boolean was = prev.put(code, now);
        return now && was != null && !was && Minecraft.getInstance().gui.screen() == null;
    }

    public static String name(int code) {
        if (code == 0) return "None";
        if (isMouseCode(code)) {
            int b = -100 - code;
            return switch (b) { case LEFT -> "Left click"; case MIDDLE -> "Middle click"; case RIGHT -> "Right click"; default -> "Mouse " + b; };
        }
        try {
            String s = InputConstants.Type.KEYBOARD.getOrCreate(code).getDisplayName().getString();
            return s.isEmpty() ? "Key " + code : s;
        } catch (Throwable t) {
            return "Key " + code;
        }
    }
}
