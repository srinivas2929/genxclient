package com.genxworld.client.modules;

import com.genxworld.client.mixin.BossHealthOverlayAccessor;
import com.genxworld.client.mixin.HudAccessor;
import com.genxworld.client.module.Category;
import com.genxworld.client.module.HudModule;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Modules;
import com.genxworld.client.module.Setting;
import com.genxworld.client.ui.HudDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Potion effects, boss bars, the block you look at, and hunger saturation. */
public final class StatusHud {
    private StatusHud() {}

    static Minecraft mc() { return Minecraft.getInstance(); }

    // ================================================================== Potion HUD

    public static final class PotionHud extends HudModule {
        final Setting.Bool hideVanilla = add(new Setting.Bool("Hide normal effect icons", true).help("Hides Minecraft's own effect icons in the top-right corner, so effects are only shown here."));
        final Setting.Bool icons = add(new Setting.Bool("Icons", true).help("Shows the picture of each effect."));
        final Setting.Bool names = add(new Setting.Bool("Names", true).help("Shows the name of each effect."));
        final Setting.Bool levels = add(new Setting.Bool("Levels", true).<Setting.Bool>showIf(names::on).help("Adds the level, like Speed II."));
        final Setting.Bool timers = add(new Setting.Bool("Time left", true).help("Shows how long each effect lasts."));
        final Setting.Bool effectColours = add(new Setting.Bool("Effect colours", true).help("Colours each name with its effect colour."));
        final Setting.Choice sort = add(new Setting.Choice("Order", 0, "Time left", "Name", "Good first").help("How effects are ordered in the list."));
        final Setting.Choice layout = add(new Setting.Choice("Layout", 0, "List", "Icons in a row").help("A list with names, or just icons next to each other."));
        final Setting.Num blinkAt = add(new Setting.Num("Blink when ending", 10, 0, 30, 1, " s").help("The effect blinks during its last seconds. 0 turns blinking off."));
        final Setting.Bool hideAmbient = add(new Setting.Bool("Hide beacon effects", false).help("Hides effects that come from a beacon."));

        public PotionHud() {
            super("potion_hud", "Potion HUD", Category.HUD, "FX", "Shows your active potion effects and how long they last, in their own movable box.", true, 1.0, 0.12);
        }

        record Row(MobEffectInstance e, String name, String time, int color) {}

        @Override protected int[] draw(GuiGraphicsExtractor g, HudDraw d, boolean preview) {
            LocalPlayer p = mc().player;
            List<MobEffectInstance> list = new ArrayList<>();
            if (p != null) for (MobEffectInstance e : p.getActiveEffects()) if (!(hideAmbient.on() && e.isAmbient())) list.add(e);
            if (list.isEmpty()) {
                if (!preview) return null;
                list.add(new MobEffectInstance(MobEffects.SPEED, 20 * 95, 1));
                list.add(new MobEffectInstance(MobEffects.STRENGTH, 20 * 44, 0));
                list.add(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 8, 0));
            }
            switch (sort.index()) {
                case 0 -> list.sort(Comparator.comparingInt(e -> e.isInfiniteDuration() ? Integer.MAX_VALUE : e.getDuration()));
                case 1 -> list.sort(Comparator.comparing(e -> e.getEffect().value().getDisplayName().getString()));
                default -> list.sort(Comparator.comparing(e -> !e.getEffect().value().isBeneficial()));
            }
            List<Row> rows = new ArrayList<>();
            for (MobEffectInstance e : list) {
                MobEffect ef = e.getEffect().value();
                String name = ef.getDisplayName().getString();
                if (levels.on() && e.getAmplifier() > 0) name += " " + roman(e.getAmplifier() + 1);
                String time = e.isInfiniteDuration() ? "**:**" : fmt(e.getDuration() / 20);
                int c = effectColours.on() ? (0xFF000000 | ef.getColor()) : d.color();
                rows.add(new Row(e, name, time, c));
            }
            if (layout.index() == 1) {
                int n = rows.size(), w = n * 20, h = timers.on() ? 28 : 20;
                d.box(0, 0, w, h);
                for (int i = 0; i < n; i++) {
                    Row r = rows.get(i);
                    if (blinking(r.e)) continue;
                    g.blitSprite(RenderPipelines.GUI_TEXTURED, Hud.getMobEffectSprite(r.e.getEffect()), i * 20 + 1, 1, 18, 18);
                    if (timers.on()) {
                        var pose = g.pose();
                        pose.pushMatrix();
                        pose.translate(i * 20 + 10, 20);
                        pose.scale(0.7f, 0.7f);
                        g.text(d.font, r.time, -d.width(r.time) / 2, 0, d.color(), textShadow.on());
                        pose.popMatrix();
                    }
                }
                return new int[]{w, h};
            }
            int rowH = icons.on() ? 20 : 11;
            int w = 0;
            for (Row r : rows) {
                int rw = (icons.on() ? 20 : 0) + (names.on() ? d.width(r.name) : 0) + (timers.on() ? (names.on() ? 6 : 0) + d.width(r.time) : 0);
                w = Math.max(w, rw);
            }
            w += 2 * HudDraw.PAD_X;
            int h = rows.size() * rowH + 2;
            d.box(0, 0, w, h);
            int y = 1;
            for (Row r : rows) {
                boolean blink = blinking(r.e);
                int x = HudDraw.PAD_X;
                if (icons.on()) {
                    if (!blink) g.blitSprite(RenderPipelines.GUI_TEXTURED, Hud.getMobEffectSprite(r.e.getEffect()), x - 1, y + 1, 18, 18);
                    x += 20;
                }
                int ty = y + (rowH - 8) / 2;
                if (names.on()) { d.text(r.name, x, ty, r.color); x += d.width(r.name) + 6; }
                if (timers.on() && !blink) d.text(r.time, names.on() ? w - HudDraw.PAD_X - d.width(r.time) : x, ty, 0xFFC8CCC9);
                y += rowH;
            }
            return new int[]{w, h};
        }

        private boolean blinking(MobEffectInstance e) {
            return blinkAt.i() > 0 && !e.isInfiniteDuration() && e.getDuration() < blinkAt.i() * 20 && (System.currentTimeMillis() / 300) % 2 == 0;
        }

        static String fmt(int s) { return s >= 3600 ? s / 3600 + ":" + String.format("%02d:%02d", s / 60 % 60, s % 60) : s / 60 + ":" + String.format("%02d", s % 60); }
        static String roman(int n) {
            String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
            return n >= 0 && n < r.length ? r[n] : String.valueOf(n);
        }

        /** Used by the Hud mixin. */
        public static boolean hideVanilla() {
            PotionHud m = Modules.get(PotionHud.class);
            return m != null && m.isEnabled() && m.hideVanilla.on();
        }
    }

    // ================================================================== Boss bar

    public static final class BossBar extends HudModule {
        final Setting.Bool show = add(new Setting.Bool("Show boss bars", true).help("Turn off to hide boss bars completely (for example on servers that use them for adverts)."));
        final Setting.Num limit = add(new Setting.Num("Most bars shown", 6, 1, 10, 1, "").help("Hides extra bars when there are many at once."));

        public BossBar() {
            super("boss_bar", "Boss Bar", Category.HUD, "BOS", "Move, resize or hide the boss health bar at the top of the screen.", false, 0.5, 0.0);
            settings.remove(background); settings.remove(backgroundColor); settings.remove(textColor); settings.remove(textShadow);
        }

        /** True when vanilla must not draw the bar itself. */
        public static boolean replacesVanilla() { return Modules.on(BossBar.class); }

        @Override protected int[] draw(GuiGraphicsExtractor g, HudDraw d, boolean preview) {
            if (!show.on()) return preview ? d.textBox("Boss bars hidden") : null;
            BossHealthOverlay overlay = ((HudAccessor) mc().gui.hud).genx$bossOverlay();
            int n = ((BossHealthOverlayAccessor) overlay).genx$events().size();
            if (n == 0) {
                if (!preview) return null;
                g.fill(0, 9, 182, 14, 0xFF6A1F7A);
                g.fill(0, 9, 130, 14, 0xFFD050F0);
                g.centeredText(d.font, "Ender Dragon", 91, 0, 0xFFFFFFFF);
                return new int[]{182, 14};
            }
            n = Math.min(n, limit.i());
            int gw = g.guiWidth();
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(-(gw / 2f - 91), -3);
            g.enableScissor(gw / 2 - 200, 0, gw / 2 + 200, 3 + n * 19);
            overlay.extractRenderState(g);
            g.disableScissor();
            pose.popMatrix();
            return new int[]{182, n * 19 - 2};
        }
    }

    // ================================================================== Block indicator

    public static final class BlockIndicator extends HudModule {
        final Setting.Bool icon = add(new Setting.Bool("Item picture", true).help("Shows a picture of the block."));
        final Setting.Bool position = add(new Setting.Bool("Block position", false).help("Shows the X, Y, Z of the block."));
        final Setting.Bool tool = add(new Setting.Bool("Needs a tool", true).help("Says when the block only drops something if mined with the right tool."));
        final Setting.Bool entities = add(new Setting.Bool("Mobs and players too", true).help("Also shows the name and health of a mob or player you look at."));

        public BlockIndicator() {
            super("block_indicator", "Block Indicator", Category.HUD, "BLK", "Shows the name of the block (or mob) you are looking at.", false, 0.5, 0.0);
        }

        @Override protected int[] draw(GuiGraphicsExtractor g, HudDraw d, boolean preview) {
            Minecraft mc = mc();
            HitResult hr = mc.hitResult;
            List<String> lines = new ArrayList<>();
            ItemStack pic = ItemStack.EMPTY;
            if (hr instanceof BlockHitResult bh && hr.getType() == HitResult.Type.BLOCK && mc.level != null) {
                BlockPos pos = bh.getBlockPos();
                BlockState st = mc.level.getBlockState(pos);
                if (st.isAir()) return preview ? sample(g, d) : null;
                lines.add(st.getBlock().getName().getString());
                if (position.on()) lines.add(pos.getX() + ", " + pos.getY() + ", " + pos.getZ());
                if (tool.on() && st.requiresCorrectToolForDrops()) lines.add("Needs the right tool");
                pic = new ItemStack(st.getBlock().asItem());
            } else if (entities.on() && hr instanceof EntityHitResult eh) {
                Entity e = eh.getEntity();
                lines.add(e.getDisplayName().getString());
                if (e instanceof LivingEntity le) lines.add(String.format(Locale.ROOT, "%.1f / %.0f health", le.getHealth() + le.getAbsorptionAmount(), le.getMaxHealth()));
            } else return preview ? sample(g, d) : null;
            return box(g, d, lines, pic);
        }

        private int[] sample(GuiGraphicsExtractor g, HudDraw d) {
            List<String> l = new ArrayList<>();
            l.add("Diamond Ore");
            if (position.on()) l.add("120, -54, 33");
            if (tool.on()) l.add("Needs the right tool");
            return box(g, d, l, new ItemStack(Items.DIAMOND_ORE));
        }

        private int[] box(GuiGraphicsExtractor g, HudDraw d, List<String> lines, ItemStack pic) {
            boolean showPic = icon.on() && !pic.isEmpty();
            int tw = 0;
            for (String l : lines) tw = Math.max(tw, d.width(l));
            int left = showPic ? 22 : HudDraw.PAD_X;
            int w = left + tw + HudDraw.PAD_X, h = Math.max(showPic ? 20 : 0, lines.size() * 10 + 2 * HudDraw.PAD_Y - 1);
            d.box(0, 0, w, h);
            if (showPic) d.item(pic, 3, (h - 16) / 2);
            int y = (h - lines.size() * 10) / 2 + 1;
            for (int i = 0; i < lines.size(); i++) { d.text(lines.get(i), left, y, i == 0 ? d.color() : 0xFFAAAAAA); y += 10; }
            return new int[]{w, h};
        }
    }

    // ================================================================== Saturation (food helper)

    public static final class Saturation extends Module {
        final Setting.Bool overlay = add(new Setting.Bool("Show saturation", true).help("Draws a golden glow over the hunger bar showing your hidden saturation (how long until you get hungry)."));
        final Setting.Bool preview = add(new Setting.Bool("Food preview", true).help("While holding food, the hunger bar shows how much it will fill up."));
        final Setting.Bool tooltip = add(new Setting.Bool("Food values in tooltip", true).help("Shows hunger and saturation points when you hover over food."));
        final Setting.Bool numbers = add(new Setting.Bool("Show numbers", false).help("Writes the exact hunger and saturation numbers next to the hunger bar."));

        public Saturation() {
            super("saturation", "Saturation", Category.HUD, "SAT", "Shows your hidden saturation and what food will give you, on the hunger bar and in item tooltips.", true);
        }

        private static final Identifier FULL = Identifier.withDefaultNamespace("hud/food_full");
        private static final Identifier HALF = Identifier.withDefaultNamespace("hud/food_half");

        /** Called after vanilla draws the hunger bar. */
        public static void afterFood(GuiGraphicsExtractor g, LivingEntity player, int top, int right) {
            Saturation m = Modules.get(Saturation.class);
            if (m == null || !m.isEnabled() || !(player instanceof net.minecraft.world.entity.player.Player p)) return;
            var food = p.getFoodData();
            int hunger = food.getFoodLevel();
            float sat = food.getSaturationLevel();
            if (m.preview.on()) {
                FoodProperties fp = p.getMainHandItem().get(DataComponents.FOOD);
                if (fp == null) fp = p.getOffhandItem().get(DataComponents.FOOD);
                if (fp != null) {
                    int newHunger = Math.min(20, hunger + fp.nutrition());
                    float pulse = 0.45f + 0.35f * (float) Math.sin(System.currentTimeMillis() / 160.0);
                    int a = Math.round(pulse * 255) << 24;
                    for (int i = hunger / 2; i < (newHunger + 1) / 2; i++) {
                        int x = right - i * 8 - 9;
                        boolean half = newHunger % 2 == 1 && i == newHunger / 2;
                        g.blitSprite(RenderPipelines.GUI_TEXTURED, half ? HALF : FULL, x, top, 9, 9, a | 0xFFFFFF);
                    }
                    sat = Math.min(newHunger, sat + fp.saturation());
                }
            }
            if (m.overlay.on() && sat > 0) {
                for (int i = 0; i < 10; i++) {
                    float part = Math.max(0, Math.min(2, sat - i * 2));
                    if (part <= 0) break;
                    int x = right - i * 8 - 9;
                    g.blitSprite(RenderPipelines.GUI_TEXTURED, part >= 1.5f ? FULL : HALF, x, top, 9, 9, 0x99FFC93A);
                }
            }
            if (m.numbers.on()) {
                String s = hunger + " | " + String.format(Locale.ROOT, "%.1f", food.getSaturationLevel());
                g.text(mc().font, s, right - 80 - mc().font.width(s) - 4, top + 1, 0xFFFFD24A, true);
            }
        }

        /** Extra tooltip line for food. */
        public static void addTooltip(ItemStack st, List<net.minecraft.network.chat.Component> lines) {
            Saturation m = Modules.get(Saturation.class);
            if (m == null || !m.isEnabled() || !m.tooltip.on()) return;
            FoodProperties fp = st.get(DataComponents.FOOD);
            if (fp == null) return;
            float satPoints = fp.saturation();
            lines.add(net.minecraft.network.chat.Component.literal("Hunger +" + fp.nutrition() + "   Saturation +" + String.format(Locale.ROOT, "%.1f", satPoints))
                .withStyle(net.minecraft.ChatFormatting.GOLD));
        }
    }
}
