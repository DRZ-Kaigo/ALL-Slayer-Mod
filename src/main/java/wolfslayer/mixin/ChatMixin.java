package wolfslayer.mixin;

import wolfslayer.Tracker;
import wolfslayer.SlayerCommand;
import wolfslayer.DropAlerts;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class ChatMixin {
    @Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
    private void allSlayerCommand(String command, CallbackInfo callback) {
        if (SlayerCommand.handle(command)) callback.cancel();
    }

    @Inject(method = "handleSystemChat", at = @At("TAIL"))
    private void wolfSlayerChat(ClientboundSystemChatPacket packet, CallbackInfo callback) {
        if (!packet.overlay()) {
            String message = packet.content().getString();
            Tracker.message(message);
            DropAlerts.onChat(message);
        }
    }
}
