package com.genxworld.client.util;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

import java.util.HashMap;
import java.util.Map;

/**
 * Keyboard/mouse polling through Minecraft's own input layer. Minecraft 26.3
 * runs on SDL instead of GLFW, so key codes are always the
 * {@link InputConstants} {@code KEY_*} values, never raw GLFW constants.
 */
public final class Input {
    private static final Map<Integer, Boolean> prev = new HashMap<>();
    private static final Map<Integer, Boolean> now = new HashMap<>();

    private Input() {}

    public static boolean keyDown(int key) {
        if (key <= 0) return false;
        try { return InputConstants.isKeyDown(key); } catch (Throwable t) { return false; }
    }

    public static boolean leftMouseDown() { return Minecraft.getInstance().mouseHandler.isLeftPressed(); }
    public static boolean rightMouseDown() { return Minecraft.getInstance().mouseHandler.isRightPressed(); }

    /** Snapshot tracked keys once per tick for edge detection. */
    public static void tick() {
        for (Integer k : now.keySet()) prev.put(k, now.get(k));
        for (Integer k : now.keySet().toArray(new Integer[0])) now.put(k, keyDown(k));
    }

    /** True on the tick a key goes from up to down. */
    public static boolean pressed(int key) {
        if (!now.containsKey(key)) { now.put(key, keyDown(key)); prev.put(key, true); return false; }
        return now.get(key) && !prev.getOrDefault(key, false);
    }

    /** Per-screen mouse tracker: call {@link #update()} once per frame. */
    public static final class Mouse {
        private boolean l, r, pl, pr;
        public void update() { pl = l; pr = r; l = leftMouseDown(); r = rightMouseDown(); }
        public boolean leftClicked() { return l && !pl; }
        public boolean leftReleased() { return !l && pl; }
        public boolean leftHeld() { return l; }
        public boolean rightClicked() { return r && !pr; }
    }

    public static String keyName(int key) {
        if (key <= 0) return "NONE";
        try {
            return InputConstants.Type.KEYBOARD.getOrCreate(key).getDisplayName().getString().toUpperCase();
        } catch (Throwable t) {
            return "KEY " + key;
        }
    }
}
