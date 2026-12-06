package com.genxworld.client.modules;

import com.genxworld.client.GenXClient;
import com.genxworld.client.mixin.GuiGraphicsInvoker;
import com.genxworld.client.module.Category;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Modules;
import com.genxworld.client.module.Setting;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * Motion blur by frame blending: after the world is drawn each frame, a copy of it is kept,
 * and the last few frames are laid over the new one, slightly see-through. The HUD is drawn
 * afterwards, so it always stays sharp.
 */
public final class MotionBlur extends Module {
    private static final int SLOTS = 4;
    final Setting.Num strength = add(new Setting.Num("Strength", 45, 5, 90, 5, "%").help("How strong the blur is. Higher values leave longer trails."));
    final Setting.Num frames = add(new Setting.Num("Trail length", 2, 1, 3, 1, " frames").help("How many earlier frames are blended in."));
    final Setting.Bool onlyMoving = add(new Setting.Bool("Only while turning", false).help("Blurs only while you move the camera quickly, never while standing still."));

    private GpuTexture[] tex;
    private GpuTextureView[] views;
    private int w, h, captured;
    private float lastYaw, lastPitch, motion;
    private boolean failed;

    public MotionBlur() {
        super("motion_blur", "Motion Blur", Category.VISUAL, "BLR", "Adds a smooth blur when you move or turn the camera, like in films. The HUD stays sharp.", false);
    }

    @Override public void onDisable() { release(); }

    private void release() {
        if (views != null) for (GpuTextureView v : views) if (v != null) v.close();
        if (tex != null) for (GpuTexture t : tex) if (t != null) t.close();
        tex = null; views = null; captured = 0;
    }

    /** Called right after the world (and hand) is drawn, before the HUD. */
    public static void capture() {
        MotionBlur m = Modules.get(MotionBlur.class);
        if (m == null || !m.isEnabled() || m.failed) return;
        try { m.doCapture(); } catch (Throwable t) { m.failed = true; m.release(); GenXClient.LOG.warn("Motion blur turned off: this graphics driver does not support it", t); }
    }

    private void doCapture() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { captured = 0; return; }
        RenderTarget main = mc.gameRenderer.mainRenderTarget();
        GpuTexture src = main.getColorTexture();
        if (src == null) return;
        int sw = src.getWidth(0), sh = src.getHeight(0);
        GpuDevice dev = RenderSystem.getDevice();
        if (tex == null || sw != w || sh != h) {
            release();
            w = sw; h = sh;
            tex = new GpuTexture[SLOTS];
            views = new GpuTextureView[SLOTS];
            for (int i = 0; i < SLOTS; i++) {
                tex[i] = dev.createTexture("genx_motion_blur_" + i, GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_SRC, src.getFormat(), w, h, 1, 1);
                views[i] = dev.createTextureView(tex[i]);
            }
        }
        dev.createCommandEncoder().copyTextureToTexture(src, tex[captured % SLOTS], 0, 0, 0, 0, 0, w, h);
        captured++;
    }

    /** Called at the start of the HUD: lays the earlier frames over the new one. */
    public static void overlay(GuiGraphicsExtractor g) {
        MotionBlur m = Modules.get(MotionBlur.class);
        if (m == null || !m.isEnabled() || m.failed || m.views == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        float yaw = mc.player.getYRot(), pitch = mc.player.getXRot();
        float turn = Math.abs(yaw - m.lastYaw) + Math.abs(pitch - m.lastPitch);
        m.lastYaw = yaw; m.lastPitch = pitch;
        m.motion = m.motion * 0.8f + Math.min(1f, turn / 6f) * 0.2f;
        float k = m.strength.f() / 100f;
        if (m.onlyMoving.on()) k *= Math.min(1f, m.motion * 3f);
        if (k < 0.02f) return;
        int n = Math.min(m.frames.i(), m.captured - 1);
        try {
            var sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            int gw = g.guiWidth(), gh = g.guiHeight();
            for (int i = n; i >= 1; i--) {
                int slot = Math.floorMod(m.captured - i, SLOTS);
                float a = k * (float) Math.pow(0.55, i - 1);
                int color = (Math.round(Math.min(1f, a) * 255) << 24) | 0xFFFFFF;
                ((GuiGraphicsInvoker) g).genx$innerBlit(RenderPipelines.GUI_TEXTURED, m.views[slot], sampler, 0, 0, gw, gh, 0f, 1f, 1f, 0f, color);
            }
        } catch (Throwable t) {
            m.failed = true;
            GenXClient.LOG.warn("Motion blur turned off", t);
        }
    }
}
