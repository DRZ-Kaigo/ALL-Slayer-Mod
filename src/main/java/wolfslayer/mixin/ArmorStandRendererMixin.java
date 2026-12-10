package wolfslayer.mixin;

import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.world.entity.decoration.ArmorStand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wolfslayer.CombatMechanics;
import wolfslayer.WolfHighlightState;

@Mixin(ArmorStandRenderer.class)
abstract class ArmorStandRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/decoration/ArmorStand;"
        + "Lnet/minecraft/client/renderer/entity/state/ArmorStandRenderState;F)V", at = @At("TAIL"))
    private void allSlayerHeadTint(ArmorStand stand, ArmorStandRenderState state, float delta, CallbackInfo ci) {
        ((WolfHighlightState) state).wolfSlayerColor(CombatMechanics.skullHighlight(stand));
    }
}
