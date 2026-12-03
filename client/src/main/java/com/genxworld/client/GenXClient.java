package com.genxworld.client;

import com.genxworld.client.config.ConfigStore;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Modules;
import com.genxworld.client.ui.Audit;
import com.genxworld.client.ui.ModMenuScreen;
import com.genxworld.client.util.Input;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** GenX Client entrypoint. Everything is driven from a few vanilla hooks (see mixin/). */
public final class GenXClient implements ClientModInitializer {
    public static final String ID = "genxclient";
    public static final String NAME = "GenX Client";
    public static final Logger LOG = LoggerFactory.getLogger(NAME);
    /** The official GEN X WORLD server — always pinned at the top of the server list. */
    public static final String SERVER_NAME = "GEN X WORLD";
    public static final String SERVER_IP = "mc.genxworld.in";

    private static int saveCountdown = -1;

    @Override
    public void onInitializeClient() {
        Modules.init();
        ConfigStore.load();
        LOG.info("{} loaded with {} modules", NAME, Modules.all().size());
    }

    /** Called at the end of every client tick (20/s). */
    public static void tick(Minecraft mc) {
        Input.tick();
        if (Input.pressed(ConfigStore.menuKey())) {
            if (mc.gui.screen() == null) mc.gui.setScreen(new ModMenuScreen(null));
            else if (mc.gui.screen() instanceof ModMenuScreen m && !m.isTyping()) m.onClose();
        }
        for (Module m : Modules.all()) {
            if (m.isEnabled()) {
                try { m.onTick(mc); } catch (Throwable t) { LOG.error("module {} tick failed", m.id, t); }
            }
        }
        if (saveCountdown > 0 && --saveCountdown == 0) ConfigStore.save();
        Audit.tick(mc);
    }

    /** Debounced config save (settings change often while dragging sliders). */
    public static void markDirty() { saveCountdown = 20; }
}
