package wolfslayer.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wolfslayer.Tracker;

@Mixin(Hud.class)
abstract class HudMixin {
    @Shadow
    private boolean isHidden;

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void wolfSlayerHud(GuiGraphicsExtractor guigraphicsextractor, DeltaTracker deltatracker, CallbackInfo callbackinfo) {
        if (!this.isHidden) {
            Minecraft minecraft = Minecraft.getInstance();
            String s = Tracker.hudText();
            if (!s.isEmpty()) {
                s = minecraft.font.plainSubstrByWidth(s, Math.max(0, guigraphicsextractor.guiWidth() - 12));
                int i = minecraft.font.width(s);
                int j = (guigraphicsextractor.guiWidth() - i) / 2;
                guigraphicsextractor.fill(j - 4, 25, j + i + 4, 40, -1072162784);
                guigraphicsextractor.text(minecraft.font, s, j, 29, -1, true);
            }

            Vec3 vec32 = Tracker.highlightPosition(deltatracker.getGameTimeDeltaPartialTick(false));
            if (vec32 != null && minecraft.level != null && minecraft.player != null && minecraft.gui.screen() == null) {
                Camera camera = minecraft.gameRenderer.mainCamera();
                Vec3 vec3 = vec32.subtract(camera.position());
                if (!(vec3.dot(new Vec3(camera.forwardVector())) <= 0.1)) {
                    Vec3 vec31 = minecraft.gameRenderer.projectPointToScreen(vec32);
                    if (Double.isFinite(vec31.x) && Double.isFinite(vec31.y) && !(Math.abs(vec31.x) >= 1.0) && !(Math.abs(vec31.y) >= 1.0)) {
                        if (minecraft.level.clip(new ClipContext(camera.position(), vec32, Block.COLLIDER, Fluid.NONE, minecraft.player)).getType()
                            == Type.MISS) {
                            int k = (int)Math.round((vec31.x + 1.0) * 0.5 * guigraphicsextractor.guiWidth());
                            int l = (int)Math.round((1.0 - vec31.y) * 0.5 * guigraphicsextractor.guiHeight());
                            wolfSlayerBrackets(guigraphicsextractor, k, l);
                        }
                    }
                }
            }
        }
    }

    @Unique
    private static void wolfSlayerBrackets(GuiGraphicsExtractor guigraphicsextractor, int i, int j) {
        for (byte b0 = -1; b0 <= 1; b0 += 2) {
            for (byte b1 = -1; b1 <= 1; b1 += 2) {
                int k = i + b0 * 10;
                int l = j + b1 * 10;
                int i1 = k - b0 * 6;
                int j1 = l - b1 * 6;
                guigraphicsextractor.fill(Math.min(k, i1), l, Math.max(k, i1) + 2, l + 2, -10402);
                guigraphicsextractor.fill(k, Math.min(l, j1), k + 2, Math.max(l, j1) + 2, -10402);
            }
        }
    }
}
