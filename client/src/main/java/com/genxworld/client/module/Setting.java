package com.genxworld.client.module;

import com.genxworld.client.GenXClient;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** A user-editable module option. Values are persisted in config/genxclient.json. */
public abstract class Setting<T> {
    public final String name;
    protected T value;
    protected final T def;

    protected Setting(String name, T def) { this.name = name; this.value = def; this.def = def; }

    public T get() { return value; }
    public void set(T v) { value = v; GenXClient.markDirty(); }
    public void reset() { set(def); }
    public abstract JsonElement toJson();
    public abstract void fromJson(JsonElement e);

    public static final class Bool extends Setting<Boolean> {
        public Bool(String name, boolean def) { super(name, def); }
        public boolean on() { return value; }
        public void toggle() { set(!value); }
        @Override public JsonElement toJson() { return new JsonPrimitive(value); }
        @Override public void fromJson(JsonElement e) { if (e != null && e.isJsonPrimitive()) value = e.getAsBoolean(); }
    }

    public static final class Int extends Setting<Integer> {
        public final int min, max, step;
        public final String suffix;
        public Int(String name, int def, int min, int max, int step, String suffix) {
            super(name, def); this.min = min; this.max = max; this.step = step; this.suffix = suffix;
        }
        public int v() { return value; }
        @Override public void set(Integer v) { super.set(Math.max(min, Math.min(max, v))); }
        public void nudge(int dir) { set(value + dir * step); }
        public double fraction() { return (value - min) / (double) (max - min); }
        public void setFraction(double f) {
            int raw = min + (int) Math.round(Math.max(0, Math.min(1, f)) * (max - min));
            set(Math.round(raw / (float) step) * step);
        }
        @Override public JsonElement toJson() { return new JsonPrimitive(value); }
        @Override public void fromJson(JsonElement e) { if (e != null && e.isJsonPrimitive()) value = Math.max(min, Math.min(max, e.getAsInt())); }
    }

    public static class Choice extends Setting<Integer> {
        public final String[] options;
        public Choice(String name, int def, String... options) { super(name, def); this.options = options; }
        public int index() { return value; }
        public String label() { return options[value]; }
        public void cycle(int dir) { set(Math.floorMod(value + dir, options.length)); }
        @Override public JsonElement toJson() { return new JsonPrimitive(value); }
        @Override public void fromJson(JsonElement e) {
            if (e != null && e.isJsonPrimitive()) value = Math.floorMod(e.getAsInt(), options.length);
        }
    }

    /** Named colour palette (cycles through GenX-friendly colours). */
    public static final class Color extends Choice {
        public static final String[] NAMES = {"White", "GenX Green", "Lime", "Aqua", "Gold", "Red", "Pink", "Purple", "Gray", "Chroma"};
        private static final int[] ARGB = {0xFFFFFFFF, 0xFF8BE33A, 0xFFB8F23A, 0xFF55FFFF, 0xFFFFC23A, 0xFFFF5555, 0xFFFF77CC, 0xFFB57CFF, 0xFFAAAAAA, 0};
        public Color(String name, int def) { super(name, def, NAMES); }
        public int argb() {
            if (ARGB[value] != 0) return ARGB[value];
            float hue = (System.currentTimeMillis() % 4000L) / 4000f;   // "Chroma" rainbow
            return 0xFF000000 | java.awt.Color.HSBtoRGB(hue, 0.6f, 1f);
        }
    }

    /** A GLFW key code; 0 = unbound. */
    public static final class Key extends Setting<Integer> {
        public Key(String name, int def) { super(name, def); }
        public int code() { return value; }
        @Override public JsonElement toJson() { return new JsonPrimitive(value); }
        @Override public void fromJson(JsonElement e) { if (e != null && e.isJsonPrimitive()) value = e.getAsInt(); }
    }
}
