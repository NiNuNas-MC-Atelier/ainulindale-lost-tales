package com.ninuna.losttales.quest;

public final class LostTalesQuestIds {
    public static final int MAX_BYTES = 256;

    private LostTalesQuestIds() {}

    public static boolean fits(String id) {
        return id != null && id.length() > 0 && utf8Bytes(id) <= MAX_BYTES;
    }

    public static int utf8Bytes(String text) {
        if (text == null) {
            return 0;
        }
        int bytes = 0;
        for (int index = 0; index < text.length(); index++) {
            char c = text.charAt(index);
            if (c < 0x80) {
                bytes += 1;
            } else if (c < 0x800) {
                bytes += 2;
            } else if (Character.isHighSurrogate(c)
                    && index + 1 < text.length()
                    && Character.isLowSurrogate(text.charAt(index + 1))) {
                bytes += 4;
                index++;
            } else {
                bytes += 3;
            }
        }
        return bytes;
    }
}
