package com.ninuna.losttales.chat;

import com.ninuna.losttales.gui.style.LostTalesColors;
import java.nio.charset.Charset;
import java.util.UUID;

public final class ChatUnseenVoice {
    public static final String NAME = "An unseen voice";
    public static final String SKIN_ID = "losttales:unseen";
    public static final UUID SENDER_ID = UUID.nameUUIDFromBytes(
            "losttales:unseen_voice".getBytes(Charset.forName("UTF-8")));

    private ChatUnseenVoice() {}

    public static int color() {
        return LostTalesColors.rgb(LostTalesColors.ROSE_GRAY);
    }

    public static boolean isUnseenSkin(String skinId) {
        return SKIN_ID.equals(skinId);
    }

    public static boolean applies(ChatChannel channel, boolean concealed,
                                  boolean narrator) {
        return concealed && !narrator && channel != null
                && channel.getRecipientRule() == ChatRecipientRule.PROXIMITY;
    }
}
