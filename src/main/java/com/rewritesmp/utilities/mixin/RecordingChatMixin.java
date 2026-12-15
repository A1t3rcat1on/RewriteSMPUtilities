package com.rewritesmp.utilities.mixin;

import com.mojang.authlib.GameProfile;
import com.rewritesmp.utilities.RewriteSMPUtilities;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundDisguisedChatPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerChatPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Locale;

@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class RecordingChatMixin {
    @Shadow
    protected abstract GameProfile playerProfile();

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void rewritesmp$recordingFilter(Packet<?> packet, CallbackInfo ci) {
        GameProfile profile = playerProfile();
        if (profile == null || !RewriteSMPUtilities.isRecording(profile.id())) return;
        if (packet instanceof ClientboundPlayerCombatKillPacket) return;
        if (packet instanceof ClientboundPlayerChatPacket || packet instanceof ClientboundDisguisedChatPacket) {
            ci.cancel();
            return;
        }
        if (packet instanceof ClientboundSystemChatPacket systemChat) {
            String message = systemChat.content().getString().toLowerCase(Locale.ROOT);
            if (!message.contains("left the game")) ci.cancel();
        }
    }
}
