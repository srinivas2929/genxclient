package com.genxworld.client.module;

import com.genxworld.client.GenXClient;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

/** A built-in GenX Client feature that can be toggled in the mod menu. */
public abstract class Module {
    public final String id;
    public final String name;
    public final String description;
    public final Category category;
    /** One or two characters drawn large on the mod card. */
    public final String glyph;
    public final List<Setting<?>> settings = new ArrayList<>();
    private boolean enabled;
    private final boolean defaultOn;
    public boolean favourite;

    protected Module(String id, String name, Category category, String glyph, String description, boolean defaultOn) {
        this.id = id; this.name = name; this.category = category; this.glyph = glyph;
        this.description = description; this.defaultOn = defaultOn; this.enabled = defaultOn;
    }

    public boolean isEnabled() { return enabled; }
    public boolean defaultOn() { return defaultOn; }

    public void setEnabled(boolean v) {
        if (v == enabled) return;
        enabled = v;
        try { if (v) onEnable(); else onDisable(); }
        catch (Throwable t) { GenXClient.LOG.error("module {} toggle failed", id, t); }
        GenXClient.markDirty();
    }

    /** Restores the persisted state without firing enable/disable side effects twice. */
    public void loadEnabled(boolean v) { enabled = v; if (v) { try { onEnable(); } catch (Throwable ignored) {} } }

    public void toggle() { setEnabled(!enabled); }

    protected <S extends Setting<?>> S add(S s) { settings.add(s); return s; }

    public void onEnable() {}
    public void onDisable() {}
    public void onTick(Minecraft mc) {}
}
