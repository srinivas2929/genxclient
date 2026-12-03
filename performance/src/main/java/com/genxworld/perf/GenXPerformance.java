package com.genxworld.perf;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** GenX Performance entrypoint. All work happens in a few lightweight mixins. */
public final class GenXPerformance implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("GenX Performance");

    @Override
    public void onInitializeClient() {
        PerfConfig.load();
        LOG.info("GenX Performance active (entity distance {} blocks, particle cap {}/tick, background FPS {})",
            PerfConfig.entityDistance, PerfConfig.particlesPerTick, PerfConfig.backgroundFps);
    }
}
