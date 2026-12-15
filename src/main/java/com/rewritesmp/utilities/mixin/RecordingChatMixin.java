package com.rewritesmp.utilities.mixin;

import com.rewritesmp.utilities.RewriteSMPUtilities;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Recording mode filters messages before signed packets are sent.
 *
 * Signed player chat is filtered through ServerPlayer.shouldFilterMessageTo,
 * which is the same recipient-level path used by vanilla chat visibility.
 * This keeps the sender/recipient last-seen acknowledgement ledgers aligned.
 *
 * Unsigned system messages are filtered at ServerPlayer.sendSystemMessage.
 */
@Mixin(ServerPlayer.class)
public abstract class RecordingChatMixin {
    @Inject(
            method = "shouldFilterMessageTo(Lnet/minecraft/server/level/ServerPlayer;)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private void rewritesmp$filterSignedChatForRecordingPlayers(
            ServerPlayer recipient,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (RewriteSMPUtilities.isRecording(recipient.getUUID())) {
            // Returning true prevents the signed chat packet from being sent
            // or added to this recipient's last-seen acknowledgement window.
            cir.setReturnValue(true);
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

        // Keep the confirmation visible when the player toggles recording mode.
        String plainText = message.getString();
        return plainText.startsWith("Recording mode enabled:")
                || plainText.startsWith("Recording mode disabled:");
    }
}
