package wolfslayer.mixin;

import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import wolfslayer.WolfHighlightState;

@Mixin(ArmorStandRenderState.class)
abstract class ArmorStandRenderStateMixin implements WolfHighlightState {
    @Unique
    private int allSlayerTint;

    @Override
    public int wolfSlayerColor() { return allSlayerTint; }

    @Override
    public void wolfSlayerColor(int color) { allSlayerTint = color; }
}
