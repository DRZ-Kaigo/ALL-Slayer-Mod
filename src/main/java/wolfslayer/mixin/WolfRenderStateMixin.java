package wolfslayer.mixin;

import net.minecraft.client.renderer.entity.state.WolfRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import wolfslayer.WolfHighlightState;

@Mixin(WolfRenderState.class)
abstract class WolfRenderStateMixin implements WolfHighlightState {
    @Unique
    private int wolfSlayerSolidColor;

    @Override
    public int wolfSlayerColor() {
        return wolfSlayerSolidColor;
    }

    @Override
    public void wolfSlayerColor(int color) {
        wolfSlayerSolidColor = color;
    }
}
