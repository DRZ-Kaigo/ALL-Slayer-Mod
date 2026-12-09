package wolfslayer;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class ChatMixin {
    @Inject(method = "handleSystemChat", at = @At("TAIL"))
    private void wolfSlayerChat(ClientboundSystemChatPacket clientboundsystemchatpacket, CallbackInfo callbackinfo) {
        if (!clientboundsystemchatpacket.overlay()) {
            Tracker.message(clientboundsystemchatpacket.content().getString());
        }
    }
}
