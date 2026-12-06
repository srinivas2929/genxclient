package com.genxworld.client.module;

/** Sidebar groups in the mod menu. */
public enum Category {
    HUD("HUD", "Things shown on your screen"),
    PVP("PvP", "Fighting helpers"),
    VISUAL("Visual", "How the game looks"),
    CAMERA("Camera", "Zoom, free look and view"),
    WORLD("World", "Waypoints, time and weather"),
    UTILITY("Utility", "Chat, tab list and more"),
    PERFORMANCE("Performance", "Smoother, faster game");

    public final String label;
    public final String blurb;
    Category(String label, String blurb) { this.label = label; this.blurb = blurb; }
}
