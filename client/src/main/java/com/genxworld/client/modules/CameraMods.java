package com.genxworld.client.modules;

import com.genxworld.client.module.Category;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Modules;
import com.genxworld.client.module.Setting;
import com.genxworld.client.util.Input;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;

/** Free look, zoom and the first-person view model. Hooks live in the mixin package. */
public final class CameraMods {
    private CameraMods() {}

    static Minecraft mc() { return Minecraft.getInstance(); }

    // ================================================================== Free look

    public static final class FreeLook extends Module {
        final Setting.Key key = add(new Setting.Key("Key", InputConstants.KEY_LALT).help("Hold (or press) this key to look around."));
        final Setting.Choice mode = add(new Setting.Choice("Mode", 0, "Hold key", "Press to switch").help("Hold the key to look around, or press it once to start and again to stop."));
        final Setting.Choice view = add(new Setting.Choice("Camera", 0, "Behind you", "In front of you", "Your eyes").help("Where the camera goes while you look around."));
        final Setting.Num sensitivity = add(new Setting.Num("Look speed", 100, 25, 250, 5, "%").help("How fast the camera turns compared to normal."));
        final Setting.Bool invert = add(new Setting.Bool("Invert up and down", false).help("Moving the mouse up looks down."));

        private static boolean active;
        private static float yaw, pitch;
        private static CameraType before;
        private boolean toggled;

        public FreeLook() {
            super("free_look", "Free Look", Category.CAMERA, "EYE", "Hold a key to turn the camera and look around you while you keep walking in the same direction. The camera never goes through walls.", false);
        }

        public static boolean active() { return active; }
        public static float yaw() { return yaw; }
        public static float pitch() { return pitch; }

        /** Mouse movement while free look is on turns the camera instead of the player. */
        public static void turn(double dx, double dy) {
            FreeLook f = Modules.get(FreeLook.class);
            float s = f.sensitivity.f() / 100f;
            yaw += (float) dx * 0.15f * s;
            pitch += (float) dy * 0.15f * s * (f.invert.on() ? -1 : 1);
            pitch = Math.max(-90f, Math.min(90f, pitch));
        }

        @Override public void onTick(Minecraft mc) {
            boolean want;
            if (mode.index() == 0) want = Input.held(key.code());
            else { if (Input.pressed(key.code())) toggled = !toggled; want = toggled; }
            if (mc.player == null) want = false;
            if (want && !active) start(mc);
            else if (!want && active) stop(mc);
        }

        private void start(Minecraft mc) {
            active = true;
            yaw = mc.player.getYRot();
            pitch = mc.player.getXRot();
            before = mc.options.getCameraType();
            switch (view.index()) {
                case 0 -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                case 1 -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                default -> {}
            }
        }

        private void stop(Minecraft mc) {
            active = false;
            toggled = false;
            if (before != null) mc.options.setCameraType(before);
            before = null;
        }

        @Override public void onDisable() { if (active) stop(mc()); }
    }

    // ================================================================== Zoom

    public static final class Zoom extends Module {
        final Setting.Key key = add(new Setting.Key("Key", InputConstants.KEY_C).help("The key that zooms in."));
        final Setting.Choice mode = add(new Setting.Choice("Mode", 0, "Hold key", "Press to switch").help("Hold to zoom, or press once to zoom and again to stop."));
        final Setting.Num amount = add(new Setting.Num("Zoom amount", 4.0, 1.5, 50.0, 0.5, 1, "x").help("How far you zoom in. 4x is like a spyglass."));
        final Setting.Bool smooth = add(new Setting.Bool("Smooth zoom", true).help("Zooms in and out with a short animation instead of instantly."));
        final Setting.Num speed = add(new Setting.Num("Animation speed", 10, 2, 30, 1, "").<Setting.Num>showIf(smooth::on).help("How fast the smooth zoom moves."));
        final Setting.Bool scroll = add(new Setting.Bool("Scroll to zoom", true).help("While zooming, the mouse wheel zooms further in or out (your hotbar does not change)."));
        final Setting.Bool slowMouse = add(new Setting.Bool("Slower mouse while zoomed", true).help("Turns the camera slower when zoomed in, so aiming is easier."));
        final Setting.Bool cinematic = add(new Setting.Bool("Cinematic camera", false).help("Smooth, floaty camera movement while zoomed."));
        final Setting.Bool hideHand = add(new Setting.Bool("Hide hand while zoomed", true).help("Hides your hand and held item while zooming."));

        private static float current = 1f, scrollFactor = 1f;
        private static long lastNanos;
        private boolean toggled, changedSmooth;
        private static boolean zooming;

        public Zoom() {
            super("zoom", "Zoom", Category.CAMERA, "Z+", "Hold a key to zoom in like a spyglass. Scroll to zoom further.", true);
        }

        public static boolean zooming() { return zooming; }

        @Override public void onTick(Minecraft mc) {
            boolean want;
            if (mode.index() == 0) want = Input.held(key.code());
            else { if (Input.pressed(key.code())) toggled = !toggled; want = toggled; }
            if (want && !zooming) scrollFactor = 1f;
            zooming = want && mc.player != null;
            boolean wantSmooth = zooming && cinematic.on();
            if (wantSmooth && !mc.options.smoothCamera) { mc.options.smoothCamera = true; changedSmooth = true; }
            else if (!wantSmooth && changedSmooth) { mc.options.smoothCamera = false; changedSmooth = false; }
        }

        @Override public void onDisable() {
            zooming = false; current = 1f;
            if (changedSmooth) { mc().options.smoothCamera = false; changedSmooth = false; }
        }

        /** Field-of-view multiplier for this frame (called from the camera). */
        public static float fovMultiplier() {
            Zoom z = Modules.get(Zoom.class);
            if (z == null || !z.isEnabled()) { current = 1f; return 1f; }
            float target = zooming ? 1f / (float) (z.amount.v() * scrollFactor) : 1f;
            long now = System.nanoTime();
            float dt = lastNanos == 0 ? 0.016f : Math.min(0.1f, (now - lastNanos) / 1e9f);
            lastNanos = now;
            if (!z.smooth.on()) current = target;
            else {
                float k = 1f - (float) Math.exp(-z.speed.f() * dt);
                current += (target - current) * k;
                if (Math.abs(current - target) < 0.0005f) current = target;
            }
            return current;
        }

        /** Mouse wheel while zooming. Returns true if the scroll was used. */
        public static boolean onScroll(double amount) {
            Zoom z = Modules.get(Zoom.class);
            if (z == null || !z.isEnabled() || !zooming || !z.scroll.on() || amount == 0) return false;
            scrollFactor *= amount > 0 ? 1.2f : 1 / 1.2f;
            float total = (float) (z.amount.v() * scrollFactor);
            if (total < 1.1f) scrollFactor = 1.1f / (float) z.amount.v();
            if (total > 80f) scrollFactor = 80f / (float) z.amount.v();
            return true;
        }

        /** Mouse sensitivity multiplier while zoomed. */
        public static double mouseScale() {
            Zoom z = Modules.get(Zoom.class);
            if (z == null || !z.isEnabled() || !z.slowMouse.on() || current >= 0.999f) return 1;
            return current;
        }

        public static boolean hideHand() {
            Zoom z = Modules.get(Zoom.class);
            return z != null && z.isEnabled() && zooming && z.hideHand.on();
        }
    }

    // ================================================================== View model

    public static final class ViewModel extends Module {
        final Setting.Num x = add(new Setting.Num("Left / right", 0, -1.0, 1.0, 0.02, 2, "").help("Moves your hand and item sideways."));
        final Setting.Num y = add(new Setting.Num("Up / down", 0, -1.0, 1.0, 0.02, 2, "").help("Moves your hand and item up or down."));
        final Setting.Num z = add(new Setting.Num("Near / far", 0, -1.0, 1.0, 0.02, 2, "").help("Moves your hand closer to or further from the camera."));
        final Setting.Num size = add(new Setting.Num("Size", 1.0, 0.3, 1.8, 0.05, 2, "x").help("Makes your hand and item bigger or smaller."));
        final Setting.Num rotX = add(new Setting.Num("Tilt up / down", 0, -90, 90, 1, "°").help("Tilts the item forwards or backwards."));
        final Setting.Num rotY = add(new Setting.Num("Turn left / right", 0, -90, 90, 1, "°").help("Turns the item sideways."));
        final Setting.Num rotZ = add(new Setting.Num("Roll", 0, -90, 90, 1, "°").help("Rolls the item clockwise or anticlockwise."));
        final Setting.Bool mirrorOffhand = add(new Setting.Bool("Mirror for off hand", true).help("The off-hand item moves the opposite way sideways, so both hands stay symmetrical."));
        final Setting.Bool offhandToo = add(new Setting.Bool("Change off hand too", true).help("Turn off to only change the main hand."));

        public ViewModel() {
            super("view_model", "View Model", Category.CAMERA, "VM", "Change where your hand and held item appear on screen: position, size and angle.", false);
        }

        /** Applied inside the per-arm pose push (see FirstPersonRendererMixin). */
        public static void apply(PoseStack pose, InteractionHand hand) {
            ViewModel v = Modules.get(ViewModel.class);
            if (v == null || !v.isEnabled()) return;
            boolean off = hand == InteractionHand.OFF_HAND;
            if (off && !v.offhandToo.on()) return;
            boolean leftHanded = mc().options.mainHand().get() == net.minecraft.world.entity.HumanoidArm.LEFT;
            boolean leftSide = off != leftHanded;
            float side = leftSide && v.mirrorOffhand.on() ? -1 : 1;
            pose.translate(v.x.f() * side, v.y.f(), -v.z.f());
            if (v.rotX.f() != 0) pose.rotateDegrees(Axis.XP, v.rotX.f());
            if (v.rotY.f() != 0) pose.rotateDegrees(Axis.YP, v.rotY.f() * side);
            if (v.rotZ.f() != 0) pose.rotateDegrees(Axis.ZP, v.rotZ.f() * side);
            float s = v.size.f();
            if (s != 1f) pose.scale(s, s, s);
        }
    }
}
