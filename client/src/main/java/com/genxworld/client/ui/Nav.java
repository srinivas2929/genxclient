package com.genxworld.client.ui;

import net.minecraft.client.gui.screens.Screen;

/** Keeps GenX screens from stacking up: switching between them never adds another "Esc" level. */
public final class Nav {
    private Nav() {}

    public interface GenXScreen { Screen parentScreen(); }

    /** The first screen below {@code s} that is not a GenX screen (null = the game itself). */
    public static Screen root(Screen s) {
        int guard = 0;
        while (s instanceof GenXScreen g && guard++ < 32) s = g.parentScreen();
        return s;
    }
}
