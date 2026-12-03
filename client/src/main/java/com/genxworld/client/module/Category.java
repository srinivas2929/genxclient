package com.genxworld.client.module;

public enum Category {
    HUD("HUD"), PVP("PvP"), VISUAL("Visual"), MOVEMENT("Movement"), UTILITY("Utility"), PERFORMANCE("Performance");

    public final String label;
    Category(String label) { this.label = label; }
}
