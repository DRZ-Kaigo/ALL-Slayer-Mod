package wolfslayer.mixin;

import wolfslayer.Tracker;
import wolfslayer.SlayerTracker;
import wolfslayer.SlayerCommand;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void wolfSlayerTick(CallbackInfo callback) {
        Tracker.update((Minecraft) (Object) this);
        SlayerTracker.update((Minecraft) (Object) this);
        SlayerCommand.openIfRequested((Minecraft) (Object) this);
    }
}
