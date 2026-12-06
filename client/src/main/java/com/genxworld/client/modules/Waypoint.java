package com.genxworld.client.modules;

/** One saved place. Saved as JSON in config/genxclient-waypoints.json. */
public final class Waypoint {
    public String name;
    public int x, y, z;
    /** Dimension path: overworld, the_nether, the_end (or a modded one). */
    public String dim = "overworld";
    public int color = 0xFFD9822B;
    /** Folder name; empty = no folder. */
    public String folder = "";
    public boolean visible = true;
    public boolean locked;
    public boolean death;
    /** Marks one block: drawn as a block outline instead of a beam. */
    public boolean block;
    /** Shown in every dimension (no Nether conversion). */
    public boolean allDims;
    public boolean beam = true;
    /** Removed automatically once you reach it. */
    public boolean temporary;
    public long created = System.currentTimeMillis();

    public Waypoint() {}

    public Waypoint(String name, int x, int y, int z, String dim, int color) {
        this.name = name; this.x = x; this.y = y; this.z = z; this.dim = dim; this.color = color;
    }

    public String folder() { return folder == null ? "" : folder; }

    public static String dimLabel(String dim) {
        return switch (dim) {
            case "overworld" -> "Overworld";
            case "the_nether" -> "Nether";
            case "the_end" -> "End";
            default -> dim.replace('_', ' ');
        };
    }
}
