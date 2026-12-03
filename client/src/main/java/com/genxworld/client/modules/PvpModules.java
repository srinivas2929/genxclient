package com.genxworld.client.modules;

import com.genxworld.client.module.Category;
import com.genxworld.client.module.HudModule;
import com.genxworld.client.module.Modules;
import com.genxworld.client.module.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Combat modules. Fed by {@link Combat#onAttack} (hooked into the attack call). */
public final class PvpModules {
    private PvpModules() {}

    public static void register() {
        Modules.register(new Reach());
        Modules.register(new Combo());
        Modules.register(new TargetHud());
        Modules.register(new TotemCounter());
    }

    /** Shared combat state. */
    public static final class Combat {
        static double lastReach = -1;
        static long lastReachAt;
        static int combo;
        static long lastHitAt;
        static int lastTargetId = -1;
        static LivingEntity target;
        static int lastHurtTime;
        private Combat() {}

        /** Called right before the client sends an attack. */
        public static void onAttack(Player attacker, Entity victim) {
            Vec3 eye = attacker.getEyePosition();
            AABB box = victim.getBoundingBox();
            double cx = Math.max(box.minX, Math.min(eye.x, box.maxX));
            double cy = Math.max(box.minY, Math.min(eye.y, box.maxY));
            double cz = Math.max(box.minZ, Math.min(eye.z, box.maxZ));
            lastReach = eye.distanceTo(new Vec3(cx, cy, cz));
            long now = System.currentTimeMillis();
            lastReachAt = now;
            if (victim.getId() == lastTargetId && now - lastHitAt < 2500) combo++;
            else combo = 1;
            lastTargetId = victim.getId();
            lastHitAt = now;
            if (victim instanceof LivingEntity le) target = le;
        }

        static void tick(Minecraft mc) {
            LocalPlayer p = mc.player;
            if (p == null) { combo = 0; target = null; return; }
            // Getting hit ends your combo.
            if (p.hurtTime > lastHurtTime) combo = 0;
            lastHurtTime = p.hurtTime;
            if (System.currentTimeMillis() - lastHitAt > 2500) combo = 0;
            if (target != null && (target.isRemoved() || System.currentTimeMillis() - lastHitAt > 8000)) target = null;
        }
    }

    public static final class Reach extends HudModule {
        final Setting.Int decimals = add(new Setting.Int("Decimals", 2, 0, 3, 1, ""));
        public Reach() { super("reach", "Reach Display", Category.PVP, "3.0", "Shows the distance of your last hit.", false, 0.45, 0.62); }
        @Override public void onTick(Minecraft mc) { Combat.tick(mc); }
        @Override protected int[] draw(GuiGraphicsExtractor g, Font f, boolean preview) {
            boolean fresh = Combat.lastReach >= 0 && System.currentTimeMillis() - Combat.lastReachAt < 3000;
            if (!fresh && !preview) return textBox(g, f, "Reach -");
            double r = fresh ? Combat.lastReach : 2.94;
            return textBox(g, f, String.format("%." + decimals.v() + "f blocks", r));
        }
    }

    public static final class Combo extends HudModule {
        public Combo() { super("combo", "Combo Counter", Category.PVP, "x3", "Counts hits landed in a row without getting hit.", false, 0.45, 0.66); }
        @Override public void onTick(Minecraft mc) { Combat.tick(mc); }
        @Override protected int[] draw(GuiGraphicsExtractor g, Font f, boolean preview) {
            int c = preview && Combat.combo == 0 ? 3 : Combat.combo;
            return textBox(g, f, c == 0 ? "No combo" : c + " Combo");
        }
    }

    public static final class TargetHud extends HudModule {
        public TargetHud() { super("target", "Target HUD", Category.PVP, "♥", "Shows the name and health of the player you are fighting.", false, 0.55, 0.45); }
        @Override public void onTick(Minecraft mc) { Combat.tick(mc); }
        @Override protected int[] draw(GuiGraphicsExtractor g, Font f, boolean preview) {
            LivingEntity t = Combat.target;
            String name; float hp, max;
            if (t == null) { if (!preview) return null; name = "Opponent"; hp = 14; max = 20; }
            else { name = t.getName().getString(); hp = t.getHealth(); max = t.getMaxHealth(); }
            int w = Math.max(110, f.width(name) + 12), h = 30;
            if (background.on()) { g.fill(0, 0, w, h, 0xB0000000); g.fill(0, 0, 2, h, 0xFF8BE33A); }
            g.text(f, name, 6, 5, color.argb(), true);
            float frac = Math.max(0, Math.min(1, hp / Math.max(1, max)));
            g.fill(6, 18, w - 6, 24, 0xFF2A2A2A);
            int c = frac > 0.5f ? 0xFF8BE33A : frac > 0.25f ? 0xFFFFC23A : 0xFFFF5555;
            g.fill(6, 18, 6 + Math.round((w - 12) * frac), 24, c);
            String hpText = String.format("%.1f ❤", hp / 2f);
            g.text(f, hpText, w - 6 - f.width(hpText), 5, 0xFFFF7777, true);
            return new int[]{w, h};
        }
    }

    abstract static class ItemCounter extends HudModule {
        private final Item item;
        private final String label;
        private ItemStack icon;
        ItemCounter(String id, String name, String glyph, String desc, Item item, String label, double x, double y) {
            super(id, name, Category.PVP, glyph, desc, false, x, y);
            this.item = item; this.label = label;
        }
        @Override protected int[] draw(GuiGraphicsExtractor g, Font f, boolean preview) {
            LocalPlayer p = Minecraft.getInstance().player;
            int n = 0;
            if (p != null) {
                var inv = p.getInventory();
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    ItemStack s = inv.getItem(i);
                    if (s.is(item)) n += s.getCount();
                }
            } else if (preview) n = 3;
            else return null;
            int w = 22 + f.width(n + " " + label), h = 18;
            if (background.on()) g.fill(0, 0, w, h, 0x8C000000);
            // Item icons need a loaded world (item components are bound when a world joins).
            // In the HUD editor on the title screen, draw a placeholder square instead.
            if (Minecraft.getInstance().level != null) {
                if (icon == null) icon = new ItemStack(item);
                g.item(icon, 1, 1);
            } else {
                g.fill(3, 3, 15, 15, 0xFFE8C24A);
            }
            g.text(f, n + " " + label, 20, 5, n == 0 ? 0xFFFF5555 : color.argb(), true);
            return new int[]{w, h};
        }
    }

    public static final class TotemCounter extends ItemCounter {
        public TotemCounter() { super("totems", "Totem Counter", "☥", "Counts Totems of Undying in your inventory.", Items.TOTEM_OF_UNDYING, "totems", 0.90, 0.60); }
    }

}
