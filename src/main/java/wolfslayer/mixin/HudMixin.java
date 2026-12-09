package wolfslayer.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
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
        String s = Tracker.hudText();
        if (!this.isHidden && !s.isEmpty()) {
            Minecraft minecraft = Minecraft.getInstance();
            int i = minecraft.font.width(s);
            int j = Math.max(4, (guigraphicsextractor.guiWidth() - i) / 2);
            guigraphicsextractor.fill(j - 4, 25, j + i + 4, 40, -1072162784);
            guigraphicsextractor.text(minecraft.font, s, j, 29, -1, true);
        }
    }
}
