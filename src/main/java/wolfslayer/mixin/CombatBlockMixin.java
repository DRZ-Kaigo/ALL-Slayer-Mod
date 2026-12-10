package wolfslayer.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wolfslayer.CombatMechanics;

@Mixin(ClientLevel.class)
abstract class CombatBlockMixin {
    @Inject(method = "setServerVerifiedBlockState", at = @At("HEAD"))
    private void allSlayerBlockUpdate(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
        CombatMechanics.onBlockUpdate((ClientLevel) (Object) this, pos, state);
    }
}
