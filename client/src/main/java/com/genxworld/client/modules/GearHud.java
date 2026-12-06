package com.genxworld.client.modules;

import com.genxworld.client.module.Category;
import com.genxworld.client.module.HudModule;
import com.genxworld.client.module.Setting;
import com.genxworld.client.ui.HudDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** Armour HUD with durability, and the low-durability warning for the tool in your hand. */
public final class GearHud {
    private GearHud() {}

    static Minecraft mc() { return Minecraft.getInstance(); }

    /** Colour for remaining durability (green, then yellow, then red). */
    static int durabilityColor(float frac) {
        frac = Math.max(0, Math.min(1, frac));
        if (frac > 0.5f) return lerp(0xFFF3D34A, 0xFF7BD64F, (frac - 0.5f) * 2);
        return lerp(0xFFF06560, 0xFFF3D34A, frac * 2);
    }

    static int lerp(int a, int b, float t) {
        int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return 0xFF000000 | Math.round(ar + (br - ar) * t) << 16 | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
    }

    static float remaining(ItemStack st) {
        if (!st.isDamageableItem() || st.getMaxDamage() <= 0) return 1f;
        return (st.getMaxDamage() - st.getDamageValue()) / (float) st.getMaxDamage();
    }

    static boolean flash() { return (System.currentTimeMillis() / 400) % 2 == 0; }

    // ================================================================== Armour HUD

    public static final class ArmorHud extends HudModule {
        final Setting.Choice layout = add(new Setting.Choice("Layout", 0, "Up and down", "Side by side").help("Stack the pieces in a column or put them in a row."));
        final Setting.Choice durability = add(new Setting.Choice("Durability text", 0, "Percent", "Uses left", "Left / Max", "None")
            .help("How the remaining durability is written next to each piece."));
        final Setting.Bool bar = add(new Setting.Bool("Durability bar", true).help("Shows the coloured bar under each item, like in your inventory."));
        final Setting.Choice colorMode = add(new Setting.Choice("Text colour", 0, "Green to red", "Text colour setting").help("Colour the numbers by how worn the item is, or use one colour."));
        final Setting.Bool mainHand = add(new Setting.Bool("Show main hand", true).help("Also shows the item in your hand."));
        final Setting.Bool offHand = add(new Setting.Bool("Show off hand", false).help("Also shows the item in your other hand."));
        final Setting.Bool emptySlots = add(new Setting.Bool("Show empty slots", false).help("Shows a faint box where you are not wearing anything."));
        final Setting.Bool bootsFirst = add(new Setting.Bool("Boots first", false).help("Lists boots at the top instead of the helmet."));
        final Setting.Num warnAt = add(new Setting.Num("Warn below", 10, 0, 50, 1, "%").help("Flashes an item red when its durability drops below this. 0 turns it off."));
        final Setting.Bool stackCount = add(new Setting.Bool("Show amounts", true).help("Shows how many you hold of things like arrows or blocks in your hand."));

        public ArmorHud() {
            super("armor_hud", "Armor HUD", Category.HUD, "ARM", "Shows the armour you are wearing and how much durability each piece has left.", true, 1.0, 0.72);
        }

        @Override protected int[] draw(GuiGraphicsExtractor g, HudDraw d, boolean preview) {
            LocalPlayer p = mc().player;
            List<ItemStack> items = new ArrayList<>();
            EquipmentSlot[] slots = bootsFirst.on()
                ? new EquipmentSlot[]{EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD}
                : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            if (p == null) {
                if (!preview) return null;
                items.add(new ItemStack(Items.DIAMOND_HELMET)); items.add(new ItemStack(Items.DIAMOND_CHESTPLATE));
                items.add(new ItemStack(Items.DIAMOND_LEGGINGS)); items.add(new ItemStack(Items.DIAMOND_BOOTS));
                if (mainHand.on()) items.add(new ItemStack(Items.DIAMOND_SWORD));
            } else {
                for (EquipmentSlot s : slots) {
                    ItemStack st = p.getItemBySlot(s);
                    if (!st.isEmpty() || emptySlots.on()) items.add(st);
                }
                if (mainHand.on() && !p.getMainHandItem().isEmpty()) items.add(p.getMainHandItem());
                if (offHand.on() && !p.getOffhandItem().isEmpty()) items.add(p.getOffhandItem());
            }
            boolean any = false;
            for (ItemStack st : items) if (!st.isEmpty()) any = true;
            if (!any && !preview) return null;

            boolean column = layout.index() == 0;
            int w = 0, h = 0, cx = 0, cy = 0;
            int pad = m().background.on() ? 2 : 0;
            // measure first for the background box
            int[] widths = new int[items.size()];
            for (int i = 0; i < items.size(); i++) widths[i] = 16 + textWidth(d, items.get(i));
            if (column) { for (int x : widths) w = Math.max(w, x); h = items.size() * 18 - 2; }
            else { for (int x : widths) w += x + 4; w -= 4; h = 16; }
            d.box(0, 0, w + 2 * pad, h + 2 * pad);
            cx = pad; cy = pad;
            for (int i = 0; i < items.size(); i++) {
                ItemStack st = items.get(i);
                drawOne(g, d, st, cx, cy);
                if (column) cy += 18; else cx += widths[i] + 4;
            }
            return new int[]{w + 2 * pad, h + 2 * pad};
        }

        private HudModule m() { return this; }

        private int textWidth(HudDraw d, ItemStack st) {
            String t = label(st);
            return t.isEmpty() ? 0 : 3 + d.width(t);
        }

        private String label(ItemStack st) {
            if (st.isEmpty()) return "";
            if (st.isDamageableItem() && durability.index() != 3) {
                int max = st.getMaxDamage(), left = max - st.getDamageValue();
                return switch (durability.index()) {
                    case 0 -> Math.round(left * 100f / Math.max(1, max)) + "%";
                    case 1 -> String.valueOf(left);
                    default -> left + "/" + max;
                };
            }
            if (stackCount.on() && st.getCount() > 1) return "x" + st.getCount();
            return "";
        }

        private void drawOne(GuiGraphicsExtractor g, HudDraw d, ItemStack st, int x, int y) {
            if (st.isEmpty()) { g.fill(x + 1, y + 1, x + 15, y + 15, 0x30FFFFFF); return; }
            float frac = remaining(st);
            boolean warn = st.isDamageableItem() && warnAt.i() > 0 && frac * 100 < warnAt.i();
            if (warn && flash()) g.fill(x, y, x + 16, y + 16, 0x66F06560);
            d.item(st, x, y);
            if (bar.on() && st.isDamageableItem() && st.isDamaged()) {
                int bw = Math.round(13 * frac);
                g.fill(x + 2, y + 13, x + 15, y + 15, 0xFF000000);
                g.fill(x + 2, y + 13, x + 2 + bw, y + 14, durabilityColor(frac));
            }
            String t = label(st);
            if (!t.isEmpty()) {
                int c = st.isDamageableItem() && colorMode.index() == 0 ? durabilityColor(frac) : d.color();
                d.text(t, x + 19, y + 4, c);
            }
        }
    }

    // ================================================================== Tool warning

    public static final class ToolWarning extends HudModule {
        final Setting.Num threshold = add(new Setting.Num("Warn below", 15, 1, 60, 1, "%").help("Warns you when the item in your hand has less durability left than this."));
        final Setting.Num usesLeft = add(new Setting.Num("Or uses left", 20, 0, 200, 5, "").help("Also warns when this many uses (or fewer) are left. 0 ignores this."));
        final Setting.Bool offHand = add(new Setting.Bool("Check off hand too", true).help("Also checks the item in your other hand, like a shield."));
        final Setting.Bool flashing = add(new Setting.Bool("Flash", true).help("Makes the warning blink so you notice it."));
        final Setting.Bool sound = add(new Setting.Bool("Play a sound", true).help("Plays a short sound once when an item gets low."));
        final Setting.Color warnColor = add(new Setting.Color("Warning colour", 0xFFF06560, false).help("Colour of the warning text."));
        private ItemStack lastWarned = ItemStack.EMPTY;

        public ToolWarning() {
            super("tool_warning", "Tool Durability Warning", Category.HUD, "!", "Warns you when the tool or weapon in your hand is about to break, so you can swap it in time.", true, 0.5, 0.78);
            noTextSettings();
        }

        private ItemStack lowItem(LocalPlayer p) {
            if (isLow(p.getMainHandItem())) return p.getMainHandItem();
            if (offHand.on() && isLow(p.getOffhandItem())) return p.getOffhandItem();
            return ItemStack.EMPTY;
        }

        private boolean isLow(ItemStack st) {
            if (st.isEmpty() || !st.isDamageableItem() || st.getMaxDamage() <= 0) return false;
            int left = st.getMaxDamage() - st.getDamageValue();
            return left * 100f / st.getMaxDamage() < threshold.v() || (usesLeft.i() > 0 && left <= usesLeft.i());
        }

        @Override public void onTick(Minecraft mc) {
            if (mc.player == null) return;
            ItemStack low = lowItem(mc.player);
            if (!low.isEmpty() && (lastWarned.isEmpty() || lastWarned.getItem() != low.getItem())) {
                if (sound.on()) {
                    try { mc.player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), 0.6f, 1.6f); } catch (Throwable ignored) {}
                }
            }
            lastWarned = low.isEmpty() ? ItemStack.EMPTY : low.copy();
        }

        @Override protected int[] draw(GuiGraphicsExtractor g, HudDraw d, boolean preview) {
            LocalPlayer p = mc().player;
            ItemStack st = p == null ? ItemStack.EMPTY : lowItem(p);
            if (st.isEmpty()) {
                if (!preview) return null;
                st = new ItemStack(Items.DIAMOND_PICKAXE);
            }
            int max = Math.max(1, st.getMaxDamage()), left = max - st.getDamageValue();
            if (preview && p == null) left = max / 10;
            String text = "Low durability!  " + left + " left";
            int w = 16 + 4 + d.width(text) + 6, h = 18;
            d.box(0, 0, w, h);
            if (!flashing.on() || flash()) g.fill(0, 0, 2, h, warnColor.argb());
            d.item(st, 3, 1);
            d.text(text, 23, 5, (!flashing.on() || flash()) ? warnColor.argb() : 0xFFFFFFFF);
            return new int[]{w, h};
        }
    }
}
