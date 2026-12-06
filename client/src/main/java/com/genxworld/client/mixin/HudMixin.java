package com.genxworld.client.mixin;

import com.genxworld.client.GenXClient;
import com.genxworld.client.modules.MotionBlur;
import com.genxworld.client.modules.PvpHud;
import com.genxworld.client.modules.StatusHud;
import com.genxworld.client.modules.UtilityMods;
import com.genxworld.client.modules.VisualMods;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The in-game HUD (Hud.extractRenderState and its parts). */
@Mixin(Hud.class)
public abstract class HudMixin {
    private boolean genx$tabPushed, genx$sbPushed;

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void genx$before(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
        com.genxworld.client.util.LagWatch.frame();
        PvpHud.Clicks.sampleFrame();
        MotionBlur.overlay(g);
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void genx$after(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
        GenXClient.renderHud(g);
    }

    @Inject(method = "extractCrosshair", at = @At("HEAD"), cancellable = true)
    private void genx$crosshair(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
        if (VisualMods.Crosshair.replacesVanilla()) { VisualMods.renderCrosshair(g); ci.cancel(); }
    }

    @Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
    private void genx$effects(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
        if (StatusHud.PotionHud.hideVanilla()) ci.cancel();
    }

    @Inject(method = "extractBossOverlay", at = @At("HEAD"), cancellable = true)
    private void genx$boss(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
        if (StatusHud.BossBar.replacesVanilla()) ci.cancel();
    }

    @Inject(method = "extractFood", at = @At("TAIL"))
    private void genx$food(GuiGraphicsExtractor g, Player player, int top, int right, CallbackInfo ci) {
        StatusHud.Saturation.afterFood(g, player, top, right);
    }

    @Inject(method = "extractTabList", at = @At("HEAD"))
    private void genx$tabStart(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
        genx$tabPushed = UtilityMods.TabList.begin(g);
    }

    @Inject(method = "extractTabList", at = @At("RETURN"))
    private void genx$tabEnd(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
        if (genx$tabPushed) { g.pose().popMatrix(); genx$tabPushed = false; }
    }

    @Inject(method = "extractScoreboardSidebar", at = @At("HEAD"), cancellable = true)
    private void genx$sbStart(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
        if (UtilityMods.Scoreboard.hidden()) { ci.cancel(); return; }
        genx$sbPushed = UtilityMods.Scoreboard.begin(g);
    }

    @Inject(method = "extractScoreboardSidebar", at = @At("RETURN"))
    private void genx$sbEnd(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
        if (genx$sbPushed) { g.pose().popMatrix(); genx$sbPushed = false; }
    }

    @Redirect(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/scores/Objective;numberFormatOrDefault(Lnet/minecraft/network/chat/numbers/NumberFormat;)Lnet/minecraft/network/chat/numbers/NumberFormat;"))
    private NumberFormat genx$numbers(Objective o, NumberFormat def) {
        return UtilityMods.Scoreboard.hideNumbers() ? BlankFormat.INSTANCE : o.numberFormatOrDefault(def);
    }
}
