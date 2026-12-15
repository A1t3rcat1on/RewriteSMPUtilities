package com.rewritesmp.utilities;

import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;

public final class RewriteVoicechatPlugin implements VoicechatPlugin {
    @Override
    public String getPluginId() {
        return "rewritesmp_utilities";
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(MicrophonePacketEvent.class, event -> {
            if (event.getSenderConnection() == null || event.getSenderConnection().getPlayer() == null) return;
            String uuid = event.getSenderConnection().getPlayer().getUuid().toString();
            try {
                if (RewriteSMPUtilities.isVoiceMuted(java.util.UUID.fromString(uuid)) && event.isCancellable()) {
                    event.cancel();
                }
            } catch (IllegalArgumentException ignored) {
            }
        });
    }
}
