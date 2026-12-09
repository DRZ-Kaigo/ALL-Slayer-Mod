package wolfslayer.mixin;

import net.minecraft.client.renderer.entity.WolfRenderer;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.world.entity.animal.wolf.Wolf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import wolfslayer.Tracker;
import wolfslayer.WolfAppearance;
import wolfslayer.WolfHighlightState;

@Mixin(WolfRenderer.class)
abstract class WolfRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/animal/wolf/Wolf;Lnet/minecraft/client/renderer/entity/state/WolfRenderState;F)V",
        at = @At("TAIL"))
    private void wolfSlayerSolidAppearance(Wolf wolf, WolfRenderState state, float delta, CallbackInfo callback) {
        WolfAppearance.apply(state, Tracker.highlightColor(wolf));
    }

    @Inject(method = "getModelTint(Lnet/minecraft/client/renderer/entity/state/WolfRenderState;)I",
        at = @At("HEAD"), cancellable = true)
    private void wolfSlayerSolidTint(WolfRenderState state, CallbackInfoReturnable<Integer> callback) {
        int color = ((WolfHighlightState) state).wolfSlayerColor();
        if (color != 0) callback.setReturnValue(color);
    }
}
