package com.genxworld.client.util;

import com.genxworld.client.GenXClient;
import net.minecraft.client.Minecraft;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.List;

/**
 * Finds the cause of short lag spikes. Measures every frame; when one is much slower than
 * normal it writes one line to the log (latest.log) saying how long chat handling and garbage
 * collection took around it. Costs a few nanoseconds per frame.
 */
public final class LagWatch {
    private static long lastFrame, chatNanos, chatCount, lastReport;
    private static double avgMs = 16;
    private static long lastGcMillis = -1;
    private static long chatStart;
    private static final List<GarbageCollectorMXBean> GCS = ManagementFactory.getGarbageCollectorMXBeans();

    private LagWatch() {}

    public static void chatStart() {
        if (Minecraft.getInstance().isSameThread()) chatStart = System.nanoTime();
    }

    public static void chatEnd() {
        if (chatStart != 0 && Minecraft.getInstance().isSameThread()) {
            chatNanos += System.nanoTime() - chatStart;
            chatCount++;
            chatStart = 0;
        }
    }

    /** Called once per rendered frame. */
    public static void frame() {
        long now = System.nanoTime();
        if (lastFrame == 0) { lastFrame = now; return; }
        double ms = (now - lastFrame) / 1e6;
        lastFrame = now;
        long gc = gcMillis();
        long gcDelta = lastGcMillis < 0 ? 0 : gc - lastGcMillis;
        lastGcMillis = gc;
        if (ms > Math.max(30, avgMs * 3) && now - lastReport > 2_000_000_000L) {
            lastReport = now;
            GenXClient.LOG.info("Lag spike: frame took {} ms (normal {} ms). Chat handling: {} ms for {} message(s). Garbage collection: {} ms.",
                Math.round(ms), Math.round(avgMs), String.format(java.util.Locale.ROOT, "%.2f", chatNanos / 1e6), chatCount, gcDelta);
        }
        if (ms < 200) avgMs = avgMs * 0.95 + ms * 0.05;
        chatNanos = 0;
        chatCount = 0;
    }

    private static long gcMillis() {
        long t = 0;
        for (GarbageCollectorMXBean b : GCS) { long v = b.getCollectionTime(); if (v > 0) t += v; }
        return t;
    }
}
