package com.ninuna.losttales.chat;

import com.ninuna.losttales.gui.style.LostTalesColors;
import java.nio.charset.Charset;
import java.util.UUID;

public final class ChatNarrator {
    public static final String NAME = "Narrator";
    public static final String SKIN_ID = "losttales:narrator";
    public static final UUID SENDER_ID = UUID.nameUUIDFromBytes(
            "losttales:narrator".getBytes(Charset.forName("UTF-8")));

    private ChatNarrator() {}

    public static int color() {
        return LostTalesColors.rgb(LostTalesColors.PARCHMENT);
    }

    public static boolean isNarratorSkin(String skinId) {
        return SKIN_ID.equals(skinId);
    }
}
