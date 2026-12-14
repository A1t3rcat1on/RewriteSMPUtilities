package com.rewritesmp.utilities.mixin;

import com.rewritesmp.utilities.RewriteSMPUtilities;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Player.class)
public abstract class PlayerMixin {
    @Redirect(method = "getDisplayName", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getName()Lnet/minecraft/network/chat/Component;"))
    private Component rewritesmp$nicknameDisplayName(Player player) {
        String nickname = RewriteSMPUtilities.getNickname(player.getUUID());
        return nickname == null ? player.getName() : Component.literal(nickname);
    }
}
