package com.genxworld.client.module;

import com.mojang.blaze3d.platform.InputConstants;

/** Settings of GenX Client itself (shown under "Client settings", never in the mod grid). */
public final class ClientSettings extends Module {
    public final Setting.Key menuKey = add(new Setting.Key("Open mod menu", InputConstants.KEY_RSHIFT)
        .help("The key that opens this menu."));
    public final Setting.Key hudKey = add(new Setting.Key("Open Edit HUD", 0)
        .help("Optional key that opens Edit HUD straight away."));
    public final Setting.Bool animations = add(new Setting.Bool("Menu animations", true)
        .help("Small smooth movements in the GenX menus. Turn off if you prefer instant changes."));
    public final Setting.Bool joinHint = add(new Setting.Bool("Show menu tip", true)
        .help("Shows a short tip about the menu key when you join a world."));

    public ClientSettings() {
        super("client", "Client settings", Category.UTILITY, "G",
            "Settings for GenX Client itself: menu keys and animations.", true);
    }
}
