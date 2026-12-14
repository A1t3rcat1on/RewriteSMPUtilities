package com.rewritesmp.utilities.mixin;

import com.rewritesmp.utilities.RewriteSMPUtilities;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Inject(method = "getTabListDisplayName", at = @At("HEAD"), cancellable = true)
    private void rewritesmp$nicknameTabName(CallbackInfoReturnable<Component> cir) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        String nickname = RewriteSMPUtilities.getNickname(player.getUUID());
        if (nickname != null) cir.setReturnValue(Component.literal(nickname));
    }
}
