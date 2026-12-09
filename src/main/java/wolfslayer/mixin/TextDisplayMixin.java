package wolfslayer.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display.TextDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import wolfslayer.TextAccessor;

@Mixin(TextDisplay.class)
abstract class TextDisplayMixin implements TextAccessor {
    @Shadow
    private Component getText() {
        throw new AssertionError("Mixin shadow");
    }

    @Override
    public Component wolfSlayerText() {
        return getText();
    }
}
