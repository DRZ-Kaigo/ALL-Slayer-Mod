package wolfslayer;

import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public final class WolfAppearance {
    private static final Identifier SOLID_TEXTURE = Identifier.fromNamespaceAndPath(
        "wolf_slayer_possession", "textures/entity/solid_wolf.png");

    private WolfAppearance() {}

    public static void apply(WolfRenderState state, int color) {
        ((WolfHighlightState) state).wolfSlayerColor(color);
        if (color == 0) return;

        state.texture = SOLID_TEXTURE;
        state.collarColor = null;
        state.bodyArmorItem = ItemStack.EMPTY;
        state.hasRedOverlay = false;
    }
}
