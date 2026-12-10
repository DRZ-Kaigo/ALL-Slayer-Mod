package wolfslayer.mixin;

import wolfslayer.Tracker;
import wolfslayer.SlayerCommand;
import wolfslayer.DropAlerts;
import wolfslayer.CombatMechanics;
import wolfslayer.SlayerTracker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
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

    @Inject(method = "handleSystemChat", at = @At(value = "INVOKE", shift = At.Shift.AFTER, target =
        "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;"
        + "Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V"))
    private void wolfSlayerChat(ClientboundSystemChatPacket packet, CallbackInfo callback) {
        Minecraft client = Minecraft.getInstance();
        String message = packet.content().getString();
        if (!packet.overlay()) {
            SlayerTracker.onSystemChat(client, message);
            Tracker.message(message);
            DropAlerts.onChat(message);
        }
        CombatMechanics.onText(client, message);
    }

    @Inject(method = "setTitleText", at = @At("TAIL"))
    private void allSlayerTitle(ClientboundSetTitleTextPacket packet, CallbackInfo callback) {
        CombatMechanics.onText(Minecraft.getInstance(), packet.text().getString());
    }

    @Inject(method = "setSubtitleText", at = @At("TAIL"))
    private void allSlayerSubtitle(ClientboundSetSubtitleTextPacket packet, CallbackInfo callback) {
        CombatMechanics.onText(Minecraft.getInstance(), packet.text().getString());
    }

    @Inject(method = "setActionBarText", at = @At("TAIL"))
    private void allSlayerActionBar(ClientboundSetActionBarTextPacket packet, CallbackInfo callback) {
        CombatMechanics.onText(Minecraft.getInstance(), packet.text().getString());
    }
}
