package com.genxworld.client.module;

import com.genxworld.client.GenXClient;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

/** A built-in GenX Client mod that can be switched on and off in the mod menu. */
public abstract class Module {
    public final String id;
    public final String name;
    /** One or two sentences in everyday words. */
    public final String description;
    public final Category category;
    /** Short text drawn in the card icon (1-3 characters). */
    public final String icon;
    public final List<Setting<?>> settings = new ArrayList<>();
    private boolean enabled;
    private final boolean defaultOn;
    public boolean favourite;

    protected Module(String id, String name, Category category, String icon, String description, boolean defaultOn) {
        this.id = id; this.name = name; this.category = category; this.icon = icon;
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

    /** Restores the saved state at startup. */
    public void loadEnabled(boolean v) {
        enabled = v;
        if (v) { try { onEnable(); } catch (Throwable t) { GenXClient.LOG.error("module {} enable failed", id, t); } }
    }

    public void toggle() { setEnabled(!enabled); }

    protected <S extends Setting<?>> S add(S s) { settings.add(s); return s; }
    protected Setting.Header header(String title) { return add(new Setting.Header(title)); }

    /** Settings that have something to show (headers excluded). */
    public boolean hasSettings() { for (Setting<?> s : settings) if (!(s instanceof Setting.Header)) return true; return false; }

    public void resetSettings() { for (Setting<?> s : settings) s.reset(); }

    public void onEnable() {}
    public void onDisable() {}
    public void onTick(Minecraft mc) {}

    protected static Minecraft mc() { return Minecraft.getInstance(); }
}
