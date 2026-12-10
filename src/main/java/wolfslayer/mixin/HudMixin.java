package wolfslayer.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wolfslayer.BossDirection;
import wolfslayer.CombatMechanics;
import wolfslayer.DropAlerts;
import wolfslayer.HealthOverlay;
import wolfslayer.Tracker;
import wolfslayer.SlayerTracker;

@Mixin(Hud.class)
abstract class HudMixin {
    @Shadow
    private boolean isHidden;

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void wolfSlayerHud(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo callback) {
        if (isHidden) return;
        Minecraft client = Minecraft.getInstance();
        drawSlayer(graphics, delta, client);
        if (client.level != null && client.gui.screen() == null) {
            HealthOverlay.draw(graphics, client);
            DropAlerts.draw(graphics, client);
            CombatMechanics.draw(graphics, client, delta.getGameTimeDeltaPartialTick(false));
        }
    }

    @org.spongepowered.asm.mixin.Unique
    private void drawSlayer(GuiGraphicsExtractor graphics, DeltaTracker delta, Minecraft client) {
        if (client.level != null && client.gui.screen() == null) {
            if (SlayerTracker.draw(graphics, client)) return;
            Vec3 boss = Tracker.bossDirectionPosition(delta.getGameTimeDeltaPartialTick(false));
            if (boss != null) BossDirection.draw(graphics, client, boss, Tracker.directionColor());
        }
        String text = Tracker.hudText();
        if (text.isEmpty()) return;
        HealthOverlay.drawStatus(graphics, client, text, 0xFFFFFFFF);
    }
}
