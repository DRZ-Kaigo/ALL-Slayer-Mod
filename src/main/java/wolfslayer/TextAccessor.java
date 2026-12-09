package wolfslayer;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display.TextDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(TextDisplay.class)
public interface TextAccessor {
    @Invoker("getText")
    Component wolfText();
}
