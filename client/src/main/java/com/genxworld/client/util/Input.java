package com.genxworld.client.util;

import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

/**
 * Raw keyboard/mouse polling straight from GLFW. Deliberately independent of
 * Minecraft's input classes (which changed shape in recent versions).
 * Must be called on the render/client thread (which owns the GL context).
 */
public final class Input {
    private static final Map<Integer, Boolean> prev = new HashMap<>();
    private static final Map<Integer, Boolean> now = new HashMap<>();

    private Input() {}

    private static long window() { return GLFW.glfwGetCurrentContext(); }

    public static boolean keyDown(int key) {
        long w = window();
        return w != 0 && key > 0 && GLFW.glfwGetKey(w, key) == GLFW.GLFW_PRESS;
    }

    public static boolean mouseDown(int button) {
        long w = window();
        return w != 0 && GLFW.glfwGetMouseButton(w, button) == GLFW.GLFW_PRESS;
    }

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
        public void update() { pl = l; pr = r; l = mouseDown(GLFW.GLFW_MOUSE_BUTTON_LEFT); r = mouseDown(GLFW.GLFW_MOUSE_BUTTON_RIGHT); }
        public boolean leftClicked() { return l && !pl; }
        public boolean leftReleased() { return !l && pl; }
        public boolean leftHeld() { return l; }
        public boolean rightClicked() { return r && !pr; }
    }

    public static String keyName(int key) {
        String n = GLFW.glfwGetKeyName(key, 0);
        if (n != null) return n.toUpperCase();
        return switch (key) {
            case GLFW.GLFW_KEY_RIGHT_SHIFT -> "RIGHT SHIFT";
            case GLFW.GLFW_KEY_LEFT_SHIFT -> "LEFT SHIFT";
            case GLFW.GLFW_KEY_RIGHT_CONTROL -> "RIGHT CTRL";
            case GLFW.GLFW_KEY_LEFT_ALT -> "LEFT ALT";
            case GLFW.GLFW_KEY_RIGHT_ALT -> "RIGHT ALT";
            case GLFW.GLFW_KEY_INSERT -> "INSERT";
            case GLFW.GLFW_KEY_TAB -> "TAB";
            default -> key <= 0 ? "NONE" : "KEY " + key;
        };
    }
}
