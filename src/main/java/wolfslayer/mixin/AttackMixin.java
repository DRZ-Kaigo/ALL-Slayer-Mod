package wolfslayer.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wolfslayer.Tracker;
import wolfslayer.SlayerTracker;

@Mixin(MultiPlayerGameMode.class)
abstract class AttackMixin {
    @Inject(method = "attack", at = @At("TAIL"))
    private void wolfSlayerAttack(Player player, Entity target, CallbackInfo callback) {
        SlayerTracker.onAttack(target);
        if (target instanceof Wolf wolf) Tracker.onWolfAttack(wolf);
    }
}
