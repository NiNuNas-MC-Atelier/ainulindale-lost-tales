package com.ninuna.losttales.fellowship.server;

import com.ninuna.losttales.chat.profanity.ChatProfanityFilter;
import com.ninuna.losttales.chat.profanity.ChatProfanityWords;
import com.ninuna.losttales.fellowship.model.Fellowship;
import com.ninuna.losttales.fellowship.model.FellowshipMark;

// Asked by the server and by the naming window, so the window greys out what the server would
// refuse.
public final class FellowshipNames {
    private FellowshipNames() {}

    public static FellowshipErrorId nameError(String name, ChatProfanityWords words) {
        if (name == null || name.length() == 0) {
            return FellowshipErrorId.NAME_MISSING;
        }
        if (name.codePointCount(0, name.length()) > Fellowship.MAX_NAME_LENGTH) {
            return FellowshipErrorId.NAME_TOO_LONG;
        }
        if (!Fellowship.isWellFormedName(name)
                || ChatProfanityFilter.hasListedWord(name, words)) {
            return FellowshipErrorId.NAME_NOT_ALLOWED;
        }
        return FellowshipErrorId.NONE;
    }

    public static FellowshipErrorId markNameError(String name, ChatProfanityWords words) {
        if (name == null || name.length() == 0) {
            return FellowshipErrorId.NAME_MISSING;
        }
        if (name.codePointCount(0, name.length()) > FellowshipMark.MAX_NAME_LENGTH) {
            return FellowshipErrorId.NAME_TOO_LONG;
        }
        if (!FellowshipMark.isValidName(name)
                || ChatProfanityFilter.hasListedWord(name, words)) {
            return FellowshipErrorId.NAME_NOT_ALLOWED;
        }
        return FellowshipErrorId.NONE;
    }
}
