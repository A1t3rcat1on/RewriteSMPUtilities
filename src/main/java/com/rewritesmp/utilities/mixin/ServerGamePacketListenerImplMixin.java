package com.rewritesmp.utilities.mixin;

import com.rewritesmp.utilities.RewriteSMPUtilities;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "broadcastChatMessage", at = @At("HEAD"), cancellable = true)
    private void rewritesmp$nicknameChat(PlayerChatMessage message, CallbackInfo ci) {
        if (RewriteSMPUtilities.isChatMuted(player.getUUID())) { ci.cancel(); return; }
        String nickname = RewriteSMPUtilities.getNickname(player.getUUID());
        if (nickname == null) return;
        player.level().getServer().getPlayerList().broadcastChatMessage(
                message, player,
                ChatType.bind(ChatType.CHAT, player.level().registryAccess(), Component.literal(nickname))
        );
        ci.cancel();
    }
}
