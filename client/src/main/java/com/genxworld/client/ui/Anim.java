package com.genxworld.client.ui;

import com.genxworld.client.config.ConfigStore;

/** Frame timing for the small menu animations (switchable off in client settings). */
public final class Anim {
    private static long last = System.nanoTime();
    private static float delta = 0.016f;
    private Anim() {}

    /** Call once per menu frame. */
    public static void frame() {
        long now = System.nanoTime();
        delta = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
    }

    /** Seconds since the previous frame; huge when animations are off, so values jump straight to their target. */
    public static float delta() { return ConfigStore.animations ? delta : 10f; }

    public static float easeOut(float t) { t = Math.max(0, Math.min(1, t)); return 1 - (1 - t) * (1 - t) * (1 - t); }
}
