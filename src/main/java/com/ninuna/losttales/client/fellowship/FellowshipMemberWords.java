package com.ninuna.losttales.client.fellowship;

import com.ninuna.losttales.fellowship.sync.FellowshipMemberAvailability;
import com.ninuna.losttales.fellowship.sync.FellowshipMemberPresence;
import net.minecraft.client.resources.I18n;

public final class FellowshipMemberWords {

    private FellowshipMemberWords() {}

    public static String keyOf(FellowshipMemberPresence presence) {
        if (presence == FellowshipMemberPresence.AWAY) {
            return "gui.losttales.fellowship.away";
        }
        if (presence == FellowshipMemberPresence.ELSEWHERE) {
            return "gui.losttales.fellowship.playing_as";
        }
        if (presence == FellowshipMemberPresence.GHOST) {
            return "gui.losttales.fellowship.ghost";
        }
        return null;
    }

    public static FellowshipMemberPresence presenceOf(
            FellowshipMemberAvailability availability,
            FellowshipMemberPresence presence) {
        if (availability == FellowshipMemberAvailability.OFFLINE) {
            return FellowshipMemberPresence.AWAY;
        }
        if (availability == FellowshipMemberAvailability.INACTIVE_CHARACTER
                && (presence == FellowshipMemberPresence.ELSEWHERE
                || presence == FellowshipMemberPresence.GHOST)) {
            return presence;
        }
        return null;
    }

    public static String of(FellowshipMemberPresence presence, String elsewhereName) {
        String key = keyOf(presence);
        if (key == null) {
            return "";
        }
        return presence == FellowshipMemberPresence.ELSEWHERE
                ? I18n.format(key, elsewhereName == null ? "" : elsewhereName)
                : I18n.format(key);
    }
}
