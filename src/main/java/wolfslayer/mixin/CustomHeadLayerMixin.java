package wolfslayer.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.object.skull.SkullModelBase;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import wolfslayer.WolfAppearance;
import wolfslayer.WolfHighlightState;

@Mixin(CustomHeadLayer.class)
abstract class CustomHeadLayerMixin {
    @Redirect(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;"
        + "ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/blockentity/SkullBlockRenderer;"
            + "submitSkull(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;"
            + "ILnet/minecraft/client/model/object/skull/SkullModelBase;Lnet/minecraft/client/renderer/rendertype/RenderType;"
            + "ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"))
    private void allSlayerSubmitSkull(float animation, PoseStack pose, SubmitNodeCollector collector, int light,
            SkullModelBase model, RenderType type, int outline, CrumblingOverlay crumbling,
            PoseStack layerPose, SubmitNodeCollector layerCollector, int layerLight, LivingEntityRenderState entity,
            float layerYaw, float layerPitch) {
        int tint = entity instanceof ArmorStandRenderState ? ((WolfHighlightState) entity).wolfSlayerColor() : 0;
        if (tint == 0) {
            SkullBlockRenderer.submitSkull(animation, pose, collector, light, model, type, outline, crumbling);
            return;
        }
        var state = new SkullModelBase.State();
        state.animationPos = animation;
        collector.submitModel(model, state, pose, RenderTypes.entitySolid(WolfAppearance.SOLID_TEXTURE),
            light, OverlayTexture.NO_OVERLAY, tint, null, outline, crumbling);
    }
}
