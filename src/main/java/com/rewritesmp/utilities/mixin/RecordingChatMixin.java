package com.rewritesmp.utilities.mixin;

import com.rewritesmp.utilities.RewriteSMPUtilities;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.OutgoingChatMessage;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Filters chat at the recipient's actual send points.
 * Cancelling before send means hidden signed chat never reaches the client
 * and therefore cannot desynchronize its last-seen message acknowledgements.
 */
@Mixin(ServerPlayer.class)
public abstract class RecordingChatMixin {
    @Inject(
            method = "sendChatMessage(Lnet/minecraft/network/chat/OutgoingChatMessage;ZLnet/minecraft/network/chat/ChatType$Bound;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void rewritesmp$filterSignedChatForRecordingPlayers(
            OutgoingChatMessage message,
            boolean filtered,
            ChatType.Bound chatType,
            CallbackInfo ci
    ) {
        if (isRecordingPlayer()) {
            ci.cancel();
        }
    }

    @Inject(
            method = "sendSystemMessage(Lnet/minecraft/network/chat/Component;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void rewritesmp$filterOneArgumentSystemMessages(Component message, CallbackInfo ci) {
        if (isRecordingPlayer() && !rewritesmp$allowedRecordingMessage(message)) {
            ci.cancel();
        }
    }

    @Inject(
            method = "sendSystemMessage(Lnet/minecraft/network/chat/Component;Z)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void rewritesmp$filterOverlayAwareSystemMessages(
            Component message,
            boolean overlay,
            CallbackInfo ci
    ) {
        if (isRecordingPlayer() && !rewritesmp$allowedRecordingMessage(message)) {
            ci.cancel();
        }
    }

    private boolean isRecordingPlayer() {
        ServerPlayer player = (ServerPlayer) (Object) this;
        return RewriteSMPUtilities.isRecording(player.getUUID());
    }

    private boolean rewritesmp$allowedRecordingMessage(Component message) {
        if (message.getContents() instanceof TranslatableContents translated) {
            String key = translated.getKey();
            // Vanilla death/kill messages and the player-left message.
            if (key.startsWith("death.") || key.equals("multiplayer.player.left")) {
                return true;
            }
        }

        // Keep the confirmation visible when recording mode is toggled.
        String plainText = message.getString();
        return plainText.startsWith("Recording mode enabled:")
                || plainText.startsWith("Recording mode disabled:");
    }
}
