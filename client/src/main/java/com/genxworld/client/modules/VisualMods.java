package com.genxworld.client.modules;

import com.genxworld.client.mixin.OverlayTextureAccessor;
import com.genxworld.client.module.Category;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Modules;
import com.genxworld.client.module.Setting;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Locale;

/** Fullbright, crosshair, block overlay, hitboxes, TNT timer and damage tint. */
public final class VisualMods {
    private VisualMods() {}

    static Minecraft mc() { return Minecraft.getInstance(); }

    // ================================================================== Fullbright

    public static final class Fullbright extends Module {
        final Setting.Choice mode = add(new Setting.Choice("Type", 0, "Brightness", "Night vision").help("Brightness keeps light and shadows, Night vision makes everything fully lit."));
        final Setting.Num level = add(new Setting.Num("Brightness", 600, 100, 1500, 25, "%").<Setting.Num>showIf(() -> mode.index() == 0).help("How bright it gets. 100% is the normal \"Bright\" setting."));
        final Setting.Bool noDarkness = add(new Setting.Bool("Remove Darkness effect", true).help("Stops the Darkness effect (from the Warden) from making your screen dark."));

        public Fullbright() {
            super("fullbright", "Fullbright", Category.VISUAL, "LUX", "See clearly in caves and at night. Your normal brightness setting is not changed.", false);
        }

        /** Applied after vanilla fills in the light map values. */
        public static void apply(LightmapRenderState s) {
            Fullbright f = Modules.get(Fullbright.class);
            if (f == null || !f.isEnabled()) return;
            if (f.mode.index() == 0) s.brightness = f.level.f() / 100f;
            else { s.nightVisionEffectIntensity = 1f; s.brightness = Math.max(s.brightness, 1f); }
            if (f.noDarkness.on()) s.darknessEffectScale = 0f;
            s.needsUpdate = true;
        }
    }

    // ================================================================== Crosshair

    public static final class Crosshair extends Module {
        final Setting.Choice style = add(new Setting.Choice("Shape", 0, "Cross", "Cross and dot", "Dot", "Circle", "Square", "T shape", "X")
            .help("The shape of your crosshair."));
        final Setting.Num size = add(new Setting.Num("Length", 5, 1, 20, 1, "px").help("How long the lines are."));
        final Setting.Num gap = add(new Setting.Num("Gap", 2, 0, 12, 1, "px").help("Empty space in the middle."));
        final Setting.Num thickness = add(new Setting.Num("Thickness", 1, 1, 5, 1, "px").help("How thick the lines are."));
        final Setting.Color color = add(new Setting.Color("Colour", 0xFFFFFFFF).help("Main crosshair colour."));
        final Setting.Bool outline = add(new Setting.Bool("Outline", true).help("Adds a dark edge so it is visible on bright blocks."));
        final Setting.Color outlineColor = add(new Setting.Color("Outline colour", 0xC0000000).<Setting.Color>showIf(outline::on).help("Colour of the edge."));
        final Setting.Bool targetColor = add(new Setting.Bool("Change colour on target", true).help("Uses a different colour when you aim at a player or mob."));
        final Setting.Color target = add(new Setting.Color("Target colour", 0xFFF06560).<Setting.Color>showIf(targetColor::on).help("Colour while aiming at a player or mob."));
        final Setting.Bool cooldown = add(new Setting.Bool("Attack cooldown bar", true).help("Shows a small bar under the crosshair while your weapon recharges."));
        final Setting.Bool thirdPerson = add(new Setting.Bool("Show in third person", false).help("Also shows the crosshair when the camera is behind you."));

        public Crosshair() {
            super("crosshair", "Custom Crosshair", Category.VISUAL, "+", "Make your own crosshair: shape, size, gap and colour.", false);
        }

        public static boolean replacesVanilla() { return Modules.on(Crosshair.class); }

        public void render(GuiGraphicsExtractor g) {
            Minecraft mc = mc();
            if (mc.player == null || (!mc.options.getCameraType().isFirstPerson() && !thirdPerson.on())) return;
            int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2, s = size.i(), gp = gap.i(), t = thickness.i();
            boolean onTarget = targetColor.on() && mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.ENTITY;
            int c = onTarget ? target.argb() : color.argb();
            int st = style.index();
            int lo = -(t / 2), hi = lo + t;
            switch (st) {
                case 0, 1, 5 -> {
                    if (st != 5) bar(g, cx + lo, cy - gp - s, t, s, c);
                    bar(g, cx + lo, cy + gp + hi - lo - t + 1, t, s, c);
                    bar(g, cx - gp - s, cy + lo, s, t, c);
                    bar(g, cx + gp + 1, cy + lo, s, t, c);
                    if (st == 1) bar(g, cx + lo, cy + lo, t, t, c);
                }
                case 2 -> bar(g, cx - Math.max(1, t), cy - Math.max(1, t), Math.max(2, t * 2), Math.max(2, t * 2), c);
                case 3 -> {
                    int r = gp + s;
                    for (int a = 0; a < 360; a += 6) {
                        double rad = Math.toRadians(a);
                        int px = (int) Math.round(cx + Math.cos(rad) * r), py = (int) Math.round(cy + Math.sin(rad) * r);
                        bar(g, px, py, t, t, c);
                    }
                }
                case 4 -> {
                    int r = gp + s;
                    bar(g, cx - r, cy - r, 2 * r + 1, t, c); bar(g, cx - r, cy + r + 1 - t, 2 * r + 1, t, c);
                    bar(g, cx - r, cy - r + t, t, 2 * r + 1 - 2 * t, c); bar(g, cx + r + 1 - t, cy - r + t, t, 2 * r + 1 - 2 * t, c);
                }
                default -> {
                    for (int i = gp; i < gp + s; i++) {
                        bar(g, cx + i, cy + i, t, t, c); bar(g, cx - i - t + 1, cy + i, t, t, c);
                        bar(g, cx + i, cy - i - t + 1, t, t, c); bar(g, cx - i - t + 1, cy - i - t + 1, t, t, c);
                    }
                }
            }
            if (cooldown.on()) {
                float k = mc.player.getAttackStrengthScale(0f);
                if (k < 1f) {
                    int w = 16, y = cy + gp + s + 4;
                    g.fill(cx - w / 2, y, cx + w / 2, y + 2, 0x80000000);
                    g.fill(cx - w / 2, y, cx - w / 2 + Math.round(w * k), y + 2, c);
                }
            }
        }

        private void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
            if (outline.on()) g.fill(x - 1, y - 1, x + w + 1, y + h + 1, outlineColor.argb());
            g.fill(x, y, x + w, y + h, c);
        }
    }

    // ================================================================== Block overlay

    public static final class BlockOverlay extends Module {
        final Setting.Color lineColor = add(new Setting.Color("Outline colour", 0xCC000000).help("Colour of the lines around the block you look at."));
        final Setting.Num lineWidth = add(new Setting.Num("Outline thickness", 2.5, 0.5, 8.0, 0.5, 1, "").help("How thick the outline is."));
        final Setting.Bool fill = add(new Setting.Bool("Fill", true).help("Also colours the faces of the block."));
        final Setting.Color fillColor = add(new Setting.Color("Fill colour", 0x22FFFFFF).<Setting.Color>showIf(fill::on).help("Colour of the block's faces (keep it see-through)."));
        final Setting.Choice shape = add(new Setting.Choice("Shape", 0, "Exact shape", "Full box").help("Follow the block's real shape (like stairs), or always draw a simple box."));
        final Setting.Bool throughWalls = add(new Setting.Bool("Show through blocks", false).help("Draws the outline even if something is in front of it."));

        public BlockOverlay() {
            super("block_overlay", "Block Overlay", Category.VISUAL, "BOX", "Change the outline around the block you are looking at: colour, thickness and fill.", false);
        }

        public static boolean replacesVanilla() { return Modules.on(BlockOverlay.class); }

        void emit(Minecraft mc) {
            if (!(mc.hitResult instanceof BlockHitResult bh) || mc.hitResult.getType() != HitResult.Type.BLOCK || mc.level == null) return;
            BlockPos pos = bh.getBlockPos();
            BlockState st = mc.level.getBlockState(pos);
            if (st.isAir()) return;
            VoxelShape vs = st.getShape(mc.level, pos);
            if (vs.isEmpty()) return;
            GizmoStyle style = fill.on() ? GizmoStyle.strokeAndFill(lineColor.argb(), lineWidth.f(), fillColor.argb()) : GizmoStyle.stroke(lineColor.argb(), lineWidth.f());
            if (shape.index() == 1) {
                var p = Gizmos.cuboid(vs.bounds().move(pos).inflate(0.002), style);
                if (throughWalls.on()) p.setAlwaysOnTop();
            } else {
                for (AABB box : vs.toAabbs()) {
                    var p = Gizmos.cuboid(box.move(pos).inflate(0.002), style);
                    if (throughWalls.on()) p.setAlwaysOnTop();
                }
            }
        }
    }

    // ================================================================== Hitboxes

    public static final class Hitboxes extends Module {
        final Setting.Bool players = add(new Setting.Bool("Players", true).help("Show hitboxes of other players."));
        final Setting.Bool mobs = add(new Setting.Bool("Mobs and animals", true).help("Show hitboxes of mobs and animals."));
        final Setting.Bool items = add(new Setting.Bool("Dropped items", false).help("Show hitboxes of items on the ground."));
        final Setting.Bool projectiles = add(new Setting.Bool("Arrows and projectiles", true).help("Show hitboxes of arrows, tridents and other things that fly."));
        final Setting.Bool others = add(new Setting.Bool("Everything else", false).help("Boats, minecarts, item frames and so on."));
        final Setting.Bool self = add(new Setting.Bool("Your own hitbox", false).help("Show your own hitbox when the camera is behind you."));
        final Setting.Color color = add(new Setting.Color("Colour", 0xFFFFFFFF).help("Colour of the boxes."));
        final Setting.Color targetColor = add(new Setting.Color("Target colour", 0xFFF06560).help("Colour of the box you are aiming at."));
        final Setting.Color hurtColor = add(new Setting.Color("Hurt colour", 0xFFF3B74A).help("Colour while the player or mob is flashing red after being hit."));
        final Setting.Num width = add(new Setting.Num("Line thickness", 2.0, 0.5, 6.0, 0.5, 1, "").help("How thick the lines are."));
        final Setting.Bool fill = add(new Setting.Bool("Fill", false).help("Lightly colours the inside of each box."));
        final Setting.Bool look = add(new Setting.Bool("Look direction", true).help("Draws a line showing where each player or mob is looking."));
        final Setting.Bool eyes = add(new Setting.Bool("Eye height", true).help("Draws a line around the box at eye level."));
        final Setting.Num range = add(new Setting.Num("Distance", 32, 4, 128, 4, " blocks").help("Only show hitboxes this close to you."));

        public Hitboxes() {
            super("hitboxes", "Hitboxes", Category.VISUAL, "HB", "Draws boxes around players, mobs and items so you can see exactly where to hit.", false);
        }

        void emit(Minecraft mc, float pt) {
            if (mc.level == null || mc.player == null) return;
            double r2 = range.v() * range.v();
            Entity target = mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult eh ? eh.getEntity() : null;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e == mc.player && (!self.on() || mc.options.getCameraType().isFirstPerson())) continue;
                if (!wanted(e)) continue;
                if (e.distanceToSqr(mc.player) > r2) continue;
                if (e.isInvisible() && !(e instanceof Player)) continue;
                Vec3 lerp = e.getPosition(pt), now = e.position();
                AABB box = e.getBoundingBox().move(lerp.x - now.x, lerp.y - now.y, lerp.z - now.z);
                int c = e == target ? targetColor.argb() : (e instanceof LivingEntity le && le.hurtTime > 0) ? hurtColor.argb() : color.argb();
                GizmoStyle st = fill.on() ? GizmoStyle.strokeAndFill(c, width.f(), (c & 0xFFFFFF) | 0x22000000) : GizmoStyle.stroke(c, width.f());
                Gizmos.cuboid(box, st);
                if (e instanceof LivingEntity) {
                    double eyeY = lerp.y + e.getEyeHeight();
                    if (eyes.on()) {
                        Gizmos.cuboid(new AABB(box.minX, eyeY - 0.01, box.minZ, box.maxX, eyeY + 0.01, box.maxZ), GizmoStyle.stroke(0xFFF06560, width.f()));
                    }
                    if (look.on()) {
                        Vec3 eye = new Vec3(lerp.x, eyeY, lerp.z);
                        Gizmos.line(eye, eye.add(e.getViewVector(pt).scale(2.0)), 0xFF4F8DFF, width.f());
                    }
                }
            }
        }

        private boolean wanted(Entity e) {
            if (e instanceof Player) return players.on();
            if (e instanceof LivingEntity) return mobs.on();
            if (e instanceof ItemEntity) return items.on();
            if (e instanceof Projectile) return projectiles.on();
            return others.on();
        }
    }

    // ================================================================== TNT timer

    public static final class TntTimer extends Module {
        final Setting.Bool decimals = add(new Setting.Bool("Show tenths", true).help("Shows 2.4 s instead of 3 s."));
        final Setting.Bool colourByTime = add(new Setting.Bool("Colour by time", true).help("Green when there is time, red when it is about to explode."));
        final Setting.Num size = add(new Setting.Num("Text size", 1.0, 0.5, 3.0, 0.1, 1, "x").help("How big the timer text is."));
        final Setting.Bool throughWalls = add(new Setting.Bool("Show through blocks", true).help("You can see the timer even behind walls."));

        public TntTimer() {
            super("tnt_timer", "TNT Timer", Category.WORLD, "TNT", "Shows a countdown above lit TNT so you know when it will explode.", false);
        }

        void emit(Minecraft mc, float pt) {
            if (mc.level == null) return;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (!(e instanceof PrimedTnt tnt)) continue;
                float secs = Math.max(0, tnt.getFuse() - pt) / 20f;
                String s = decimals.on() ? String.format(Locale.ROOT, "%.1f s", secs) : (int) Math.ceil(secs) + " s";
                int c = colourByTime.on() ? GearHud.durabilityColor(Math.min(1f, secs / 4f)) : 0xFFFFFFFF;
                Vec3 p = e.getPosition(pt).add(0, e.getBbHeight() + 0.5, 0);
                var props = Gizmos.billboardText(s, p, TextGizmo.Style.forColorAndCentered(c).withScale(TextGizmo.Style.DEFAULT_SCALE * size.f()));
                if (throughWalls.on()) props.setAlwaysOnTop();
            }
        }
    }

    // ================================================================== Damage tint

    public static final class DamageTint extends Module {
        final Setting.Color color = add(new Setting.Color("Colour", 0x997BD64F).help("The colour players and mobs flash when they get hit. The see-through amount sets how strong it is."));

        private int applied = 0;
        private int[] original;

        public DamageTint() {
            super("damage_tint", "Damage Tint", Category.VISUAL, "HIT", "Change the red flash players and mobs get when they are hit to any colour you like.", false);
        }

        @Override public void onTick(Minecraft mc) {
            int want = color.argb();
            if (want != applied) write(want);
        }

        @Override public void onDisable() { restore(); }

        private DynamicTexture texture() {
            return ((OverlayTextureAccessor) mc().gameRenderer.overlayTexture()).genx$texture();
        }

        private void write(int argb) {
            try {
                DynamicTexture t = texture();
                NativeImage img = t.getPixels();
                if (img == null) return;
                if (original == null) {
                    original = new int[16 * 8];
                    for (int y = 0; y < 8; y++) for (int x = 0; x < 16; x++) original[y * 16 + x] = img.getPixel(x, y);
                }
                for (int y = 0; y < 8; y++) for (int x = 0; x < 16; x++) img.setPixel(x, y, argb);
                t.upload();
                applied = argb;
            } catch (Throwable ignored) {}
        }

        private void restore() {
            if (original == null) return;
            try {
                DynamicTexture t = texture();
                NativeImage img = t.getPixels();
                for (int y = 0; y < 8; y++) for (int x = 0; x < 16; x++) img.setPixel(x, y, original[y * 16 + x]);
                t.upload();
            } catch (Throwable ignored) {}
            applied = 0;
        }
    }

    // ================================================================== world gizmos (called once per frame)

    /** Called from GameRenderer.extract while Minecraft collects this frame's world overlays. */
    public static void emitWorldOverlays(float partialTick) {
        Minecraft mc = mc();
        if (mc.level == null || mc.player == null) return;
        try { if (Modules.on(BlockOverlay.class)) Modules.get(BlockOverlay.class).emit(mc); } catch (Throwable ignored) {}
        try { if (Modules.on(Hitboxes.class)) Modules.get(Hitboxes.class).emit(mc, partialTick); } catch (Throwable ignored) {}
        try { if (Modules.on(TntTimer.class)) Modules.get(TntTimer.class).emit(mc, partialTick); } catch (Throwable ignored) {}
        try { if (Modules.on(WorldMods.Waypoints.class)) Modules.get(WorldMods.Waypoints.class).emitBeams(mc, partialTick); } catch (Throwable ignored) {}
    }

    /** Draws the custom crosshair in place of the vanilla one. */
    public static void renderCrosshair(GuiGraphicsExtractor g) {
        Crosshair c = Modules.get(Crosshair.class);
        if (c != null && c.isEnabled()) c.render(g);
    }
}
