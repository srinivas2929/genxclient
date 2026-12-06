package com.genxworld.client.module;

import com.genxworld.client.GenXClient;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.function.BooleanSupplier;

/**
 * A user-editable module option, shown on the module's settings page with a short
 * plain-language explanation. Values are saved in config/genxclient.json.
 */
public abstract class Setting<T> {
    public final String name;
    /** One short sentence in everyday words: what this option does. */
    public String help = "";
    protected T value;
    protected final T def;
    private BooleanSupplier visible = () -> true;

    protected Setting(String name, T def) { this.name = name; this.value = def; this.def = def; }

    public T get() { return value; }
    public void set(T v) { value = v; GenXClient.markDirty(); }
    public void reset() { set(def); }
    public boolean isDefault() { return java.util.Objects.equals(value, def); }
    public boolean visible() { return visible.getAsBoolean(); }
    public abstract JsonElement toJson();
    public abstract void fromJson(JsonElement e);
    /** Key used in the config file (stable even if the label changes). */
    public String key() { return name; }

    @SuppressWarnings("unchecked")
    public <S extends Setting<T>> S help(String text) { this.help = text; return (S) this; }
    @SuppressWarnings("unchecked")
    public <S extends Setting<T>> S showIf(BooleanSupplier cond) { this.visible = cond; return (S) this; }

    // ------------------------------------------------------------------ types

    public static final class Bool extends Setting<Boolean> {
        public Bool(String name, boolean def) { super(name, def); }
        public boolean on() { return value; }
        public void toggle() { set(!value); }
        @Override public JsonElement toJson() { return new JsonPrimitive(value); }
        @Override public void fromJson(JsonElement e) { if (e != null && e.isJsonPrimitive()) value = e.getAsBoolean(); }
    }

    /** A number with a slider. {@code decimals} = digits shown after the point. */
    public static final class Num extends Setting<Double> {
        public final double min, max, step;
        public final int decimals;
        public final String suffix;
        public Num(String name, double def, double min, double max, double step, int decimals, String suffix) {
            super(name, def); this.min = min; this.max = max; this.step = step; this.decimals = decimals; this.suffix = suffix;
        }
        public Num(String name, int def, int min, int max, int step, String suffix) { this(name, def, min, max, step, 0, suffix); }
        public double v() { return value; }
        public int i() { return (int) Math.round(value); }
        public float f() { return value.floatValue(); }
        @Override public void set(Double v) {
            double c = Math.max(min, Math.min(max, v));
            if (step > 0) c = min + Math.round((c - min) / step) * step;
            super.set(Math.max(min, Math.min(max, c)));
        }
        public void nudge(int dir) { set(value + dir * (step > 0 ? step : (max - min) / 100)); }
        public double fraction() { return (value - min) / (max - min); }
        public void setFraction(double f) { set(min + Math.max(0, Math.min(1, f)) * (max - min)); }
        public String display() {
            String n = decimals == 0 ? String.valueOf(Math.round(value)) : String.format(java.util.Locale.ROOT, "%." + decimals + "f", value);
            return n + suffix;
        }
        @Override public JsonElement toJson() { return new JsonPrimitive(value); }
        @Override public void fromJson(JsonElement e) {
            if (e != null && e.isJsonPrimitive()) value = Math.max(min, Math.min(max, e.getAsDouble()));
        }
    }

    public static class Choice extends Setting<Integer> {
        public final String[] options;
        public Choice(String name, int def, String... options) { super(name, def); this.options = options; }
        public int index() { return value; }
        public boolean is(int i) { return value == i; }
        public String label() { return options[value]; }
        public void cycle(int dir) { set(Math.floorMod(value + dir, options.length)); }
        @Override public JsonElement toJson() { return new JsonPrimitive(value); }
        @Override public void fromJson(JsonElement e) {
            if (e != null && e.isJsonPrimitive()) value = Math.floorMod(e.getAsInt(), options.length);
        }
    }

    /** ARGB colour with an optional rainbow ("chroma") mode. Edited with the colour picker. */
    public static final class Color extends Setting<Integer> {
        public final boolean alpha;
        private boolean chroma;
        private final boolean defChroma;
        public Color(String name, int argb, boolean alpha) { super(name, argb); this.alpha = alpha; this.defChroma = false; }
        public Color(String name, int argb) { this(name, argb, true); }
        public boolean chroma() { return chroma; }
        public void setChroma(boolean c) { chroma = c; GenXClient.markDirty(); }
        /** Colour to draw with right now (chroma cycles through the rainbow). */
        public int argb() {
            if (!chroma) return value;
            float hue = (System.currentTimeMillis() % 5000L) / 5000f;
            return (value & 0xFF000000) | (java.awt.Color.HSBtoRGB(hue, 0.7f, 1f) & 0xFFFFFF);
        }
        public int raw() { return value; }
        @Override public void reset() { super.reset(); chroma = defChroma; }
        @Override public boolean isDefault() { return super.isDefault() && chroma == defChroma; }
        @Override public JsonElement toJson() { return new JsonPrimitive(String.format("#%08X%s", value, chroma ? "~" : "")); }
        @Override public void fromJson(JsonElement e) {
            if (e == null || !e.isJsonPrimitive()) return;
            String s = e.getAsString().trim();
            chroma = s.endsWith("~");
            s = s.replace("~", "").replace("#", "");
            try { value = (int) Long.parseLong(s, 16); if (s.length() <= 6) value |= 0xFF000000; } catch (NumberFormatException ignored) {}
        }
    }

    /** A key or mouse button. Codes are InputConstants KEY_* values; mouse buttons are stored as -100 - button. 0 = none. */
    public static final class Key extends Setting<Integer> {
        public Key(String name, int def) { super(name, def); }
        public int code() { return value; }
        public boolean bound() { return value != 0; }
        @Override public JsonElement toJson() { return new JsonPrimitive(value); }
        @Override public void fromJson(JsonElement e) { if (e != null && e.isJsonPrimitive()) value = e.getAsInt(); }
    }

    public static final class Text extends Setting<String> {
        public final int maxLength;
        public Text(String name, String def, int maxLength) { super(name, def); this.maxLength = maxLength; }
        @Override public JsonElement toJson() { return new JsonPrimitive(value); }
        @Override public void fromJson(JsonElement e) { if (e != null && e.isJsonPrimitive()) value = e.getAsString(); }
    }

    /** A section title on the settings page (not saved). */
    public static final class Header extends Setting<Boolean> {
        public Header(String title) { super(title, true); }
        @Override public JsonElement toJson() { return null; }
        @Override public void fromJson(JsonElement e) {}
        @Override public String key() { return "#" + name; }
    }

    /** A button on the settings page that runs an action (not saved). */
    public static final class Action extends Setting<Boolean> {
        public final String buttonLabel;
        public final Runnable action;
        public Action(String name, String buttonLabel, Runnable action) { super(name, true); this.buttonLabel = buttonLabel; this.action = action; }
        @Override public JsonElement toJson() { return null; }
        @Override public void fromJson(JsonElement e) {}
        @Override public String key() { return "!" + name; }
    }
}
